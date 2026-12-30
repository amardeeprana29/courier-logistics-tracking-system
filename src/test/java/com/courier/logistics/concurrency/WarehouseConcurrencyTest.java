
package com.courier.logistics.concurrency;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class WarehouseConcurrencyTest {

    private static final String BASE_URL =
            "http://localhost:8080/api/shipments";

    private static final HttpClient CLIENT =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    public static void main(String[] args) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        try {

            Future<HttpResponse<String>> requestA =
                    executor.submit(() -> updateStatus(
                            11L, readyLatch, startLatch));

            Future<HttpResponse<String>> requestB =
                    executor.submit(() -> updateStatus(
                            12L, readyLatch, startLatch));

            if (!readyLatch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Request threads were not ready");
            }

            System.out.println(
                    "Starting concurrent warehouse receipt requests...");

            startLatch.countDown();

            HttpResponse<String> responseA =
                    requestA.get(90, TimeUnit.SECONDS);

            HttpResponse<String> responseB =
                    requestB.get(90, TimeUnit.SECONDS);

            printResponse(11L, responseA);
            printResponse(12L, responseB);

            boolean passed =
                    (responseA.statusCode() == 200
                    && responseB.statusCode() == 409)
                    ||
                    (responseA.statusCode() == 409
                    && responseB.statusCode() == 200);

            System.out.println(
                    "\n========================================");

            System.out.println(
                    passed
                    ? "FT-02 HTTP RESULT: PASS"
                    : "FT-02 HTTP RESULT: FAIL");

            System.out.println(
                    "MySQL verification is still required.");

            System.out.println(
                    "========================================");

        } finally {

            startLatch.countDown();
            executor.shutdownNow();
        }
    }

    private static HttpResponse<String> updateStatus(
            Long shipmentId,
            CountDownLatch readyLatch,
            CountDownLatch startLatch) throws Exception {

        String requestBody = """
                {
                    "status": "IN_WAREHOUSE",
                    "location": "Bengaluru Advanced Logistics Hub",
                    "remarks": "FT-02 concurrent warehouse receipt"
                }
                """;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        BASE_URL + "/" + shipmentId + "/status"))
                .timeout(Duration.ofSeconds(75))
                .header("Content-Type", "application/json")
                .method(
                        "PATCH",
                        HttpRequest.BodyPublishers.ofString(
                                requestBody))
                .build();

        readyLatch.countDown();

        startLatch.await();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString());
    }

    private static void printResponse(
            Long shipmentId,
            HttpResponse<String> response) {

        System.out.println(
                "\n========== SHIPMENT "
                + shipmentId + " ==========");

        System.out.println(
                "HTTP Status: " + response.statusCode());

        System.out.println(
                "Response Body: " + response.body());
    }
}
