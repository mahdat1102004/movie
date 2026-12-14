
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `payment_db` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `payment_db`;
DROP TABLE IF EXISTS `incident_actions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `incident_actions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(30) NOT NULL,
  `actor` varchar(100) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `message` varchar(1000) DEFAULT NULL,
  `note` varchar(1000) DEFAULT NULL,
  `success` bit(1) NOT NULL,
  `incident_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3awm6466w4p16xpmswrt2lg8b` (`incident_id`),
  CONSTRAINT `FK3awm6466w4p16xpmswrt2lg8b` FOREIGN KEY (`incident_id`) REFERENCES `incidents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `incidents`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `incidents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` bigint DEFAULT NULL,
  `booking_id` varchar(36) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `error_message` varchar(1000) DEFAULT NULL,
  `occurrences` int NOT NULL,
  `payload` text,
  `resolution_note` varchar(1000) DEFAULT NULL,
  `resolved_at` datetime(6) DEFAULT NULL,
  `resolved_by` varchar(100) DEFAULT NULL,
  `routing_key` varchar(100) DEFAULT NULL,
  `source_queue` varchar(100) DEFAULT NULL,
  `source_service` varchar(50) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `title` varchar(255) NOT NULL,
  `txn_ref` varchar(40) DEFAULT NULL,
  `type` varchar(30) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` varchar(36) DEFAULT NULL,
  `user_name` varchar(100) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_incident_status` (`status`,`created_at`),
  KEY `idx_incident_booking` (`booking_id`),
  KEY `idx_incident_txn` (`txn_ref`),
  CONSTRAINT `incidents_chk_1` CHECK ((`status` in (_utf8mb4'OPEN',_utf8mb4'RESOLVED'))),
  CONSTRAINT `incidents_chk_2` CHECK ((`type` in (_utf8mb4'DLQ_MESSAGE',_utf8mb4'CHARGED_NO_SEAT',_utf8mb4'REFUND_FAILED',_utf8mb4'STUCK_ORDER',_utf8mb4'AMOUNT_MISMATCH')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `mock_vnpay_transactions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `mock_vnpay_transactions` (
  `txn_ref` varchar(40) NOT NULL,
  `amount` bigint NOT NULL,
  `bank_code` varchar(20) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `pay_date` varchar(14) DEFAULT NULL,
  `refunded` bit(1) NOT NULL,
  `response_code` varchar(10) DEFAULT NULL,
  `transaction_no` varchar(30) DEFAULT NULL,
  `transaction_status` varchar(10) DEFAULT NULL,
  PRIMARY KEY (`txn_ref`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `id` varchar(36) NOT NULL,
  `amount` bigint NOT NULL,
  `bank_code` varchar(20) DEFAULT NULL,
  `booking_confirmed_at` datetime(6) DEFAULT NULL,
  `booking_id` varchar(36) NOT NULL,
  `confirm_republish_count` int NOT NULL DEFAULT '0',
  `confirm_source` varchar(20) DEFAULT NULL,
  `create_date` varchar(14) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `last_error` varchar(500) DEFAULT NULL,
  `mode` varchar(10) NOT NULL,
  `order_info` varchar(255) DEFAULT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `pay_date` varchar(14) DEFAULT NULL,
  `pay_url` varchar(2000) DEFAULT NULL,
  `refund_attempts` int NOT NULL DEFAULT '0',
  `refund_kind` varchar(30) DEFAULT NULL,
  `refund_reason` varchar(255) DEFAULT NULL,
  `refund_requested_at` datetime(6) DEFAULT NULL,
  `refund_transaction_no` varchar(30) DEFAULT NULL,
  `refunded_at` datetime(6) DEFAULT NULL,
  `response_code` varchar(10) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `transaction_no` varchar(30) DEFAULT NULL,
  `transaction_status` varchar(10) DEFAULT NULL,
  `txn_ref` varchar(40) NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `user_id` varchar(36) NOT NULL,
  `user_name` varchar(100) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK4ep1o8bar8umvb8vdt3f1awyu` (`txn_ref`),
  KEY `idx_payment_booking` (`booking_id`),
  KEY `idx_payment_status_created` (`status`,`created_at`),
  CONSTRAINT `payments_chk_1` CHECK ((`status` in (_utf8mb4'PENDING',_utf8mb4'SUCCESS',_utf8mb4'FAILED',_utf8mb4'EXPIRED',_utf8mb4'REFUND_PENDING',_utf8mb4'REFUNDED',_utf8mb4'REFUND_FAILED')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `reconcile_items`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reconcile_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(30) NOT NULL,
  `amount` bigint DEFAULT NULL,
  `booking_id` varchar(36) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `detail` varchar(500) DEFAULT NULL,
  `payment_id` varchar(36) DEFAULT NULL,
  `txn_ref` varchar(40) DEFAULT NULL,
  `run_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_reconcile_item_booking` (`booking_id`),
  KEY `FK4l8cu9b1900nxssgaophx7u6l` (`run_id`),
  CONSTRAINT `FK4l8cu9b1900nxssgaophx7u6l` FOREIGN KEY (`run_id`) REFERENCES `reconcile_runs` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `reconcile_runs`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `reconcile_runs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `cancelled` int NOT NULL,
  `confirmed` int NOT NULL,
  `duration_ms` bigint DEFAULT NULL,
  `errors` int NOT NULL,
  `finished_at` datetime(6) DEFAULT NULL,
  `incidents` int NOT NULL,
  `refunded` int NOT NULL,
  `republished` int NOT NULL,
  `scanned` int NOT NULL,
  `started_at` datetime(6) NOT NULL,
  `trigger_by` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_reconcile_started` (`started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

