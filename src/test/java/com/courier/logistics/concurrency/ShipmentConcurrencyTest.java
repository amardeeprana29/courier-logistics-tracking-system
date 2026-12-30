
package com.courier.logistics.concurrency;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class ShipmentConcurrencyTest {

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
                    executor.submit(() -> sendRequest(
                            1L,
                            "Test Customer A",
                            readyLatch,
                            startLatch));

            Future<HttpResponse<String>> requestB =
                    executor.submit(() -> sendRequest(
                            7L,
                            "Test Customer B",
                            readyLatch,
                            startLatch));

            // Wait until both threads are ready
            if (!readyLatch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Request threads were not ready");
            }

            System.out.println(
                    "Starting concurrent shipment requests...");

            // Release both threads together
            startLatch.countDown();

            HttpResponse<String> responseA =
                    requestA.get(90, TimeUnit.SECONDS);

            HttpResponse<String> responseB =
                    requestB.get(90, TimeUnit.SECONDS);

            printResponse("REQUEST A", responseA);
            printResponse("REQUEST B", responseB);

            boolean passed =
                    (responseA.statusCode() == 201
                    && responseB.statusCode() == 409)
                    ||
                    (responseA.statusCode() == 409
                    && responseB.statusCode() == 201);

            System.out.println(
                    "\n========================================");

            System.out.println(
                    passed
                    ? "FT-01 HTTP RESULT: PASS"
                    : "FT-01 HTTP RESULT: FAIL");

            System.out.println(
                    "MySQL verification is still required.");

            System.out.println(
                    "========================================");

        } finally {

            startLatch.countDown();
            executor.shutdownNow();
        }
    }

    private static HttpResponse<String> sendRequest(
            Long customerId,
            String senderName,
            CountDownLatch readyLatch,
            CountDownLatch startLatch) throws Exception {

        String requestBody = """
                {
                    "customerId": %d,
                    "deliveryAgentId": 1,
                    "warehouseId": 1,
                    "source": "Electronic City, Bengaluru",
                    "destination": "BTM Layout, Bengaluru",
                    "weight": 5.00,
                    "senderName": "%s",
                    "senderContact": "9000000001",
                    "pickupAddress": "Electronic City Phase 1, Bengaluru",
                    "pickupPincode": "560100",
                    "receiverName": "Test Receiver",
                    "receiverContact": "9000000002",
                    "deliveryAddress": "BTM Layout Stage 2, Bengaluru",
                    "deliveryPincode": "560076",
                    "deliveryDate": "%s",
                    "paymentMethod": "UPI",
                    "specialInstructions": "FT-01 concurrency testing",
                    "packageEntity": {
                        "packageType": "ELECTRONICS",
                        "packageCount": 1,
                        "fragile": true,
                        "length": 40,
                        "width": 30,
                        "height": 20,
                        "description": "Concurrency test package"
                    }
                }
                """.formatted(
                        customerId,
                        senderName,
                        LocalDate.now().plusDays(3));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL))
                .timeout(Duration.ofSeconds(75))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody))
                .build();

        readyLatch.countDown();

        startLatch.await();

        return CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString());
    }

    private static void printResponse(
            String requestName,
            HttpResponse<String> response) {

        System.out.println(
                "\n========== " + requestName + " ==========");

        System.out.println(
                "HTTP Status: " + response.statusCode());

        System.out.println(
                "Response Body: " + response.body());
    }
}
