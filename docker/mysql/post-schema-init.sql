USE courier_logistics_docker_db;

-- 1. Create security lock table
CREATE TABLE IF NOT EXISTS security_locks (
    lock_name VARCHAR(50) NOT NULL,
    PRIMARY KEY (lock_name)
) ENGINE=InnoDB
DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;

-- 2. Initialize account management lock
INSERT INTO security_locks (lock_name)
VALUES ('ACCOUNT_MANAGEMENT')
ON DUPLICATE KEY UPDATE lock_name = 'ACCOUNT_MANAGEMENT';

-- 3. Enforce account role association rules
ALTER TABLE user_accounts
ADD CONSTRAINT chk_user_account_role_association
CHECK (
    (
        role IN ('ADMIN', 'OPERATIONS_MANAGER')
        AND customer_id IS NULL
        AND delivery_agent_id IS NULL
    )
    OR
    (
        role = 'CUSTOMER'
        AND customer_id IS NOT NULL
        AND delivery_agent_id IS NULL
    )
    OR
    (
        role = 'DELIVERY_AGENT'
        AND customer_id IS NULL
        AND delivery_agent_id IS NOT NULL
    )
);
