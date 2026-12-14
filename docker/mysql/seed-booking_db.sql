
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

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `booking_db` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `booking_db`;
DROP TABLE IF EXISTS `booking_seats`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `booking_seats` (
  `id` varchar(36) NOT NULL,
  `price` bigint NOT NULL,
  `seat_id` varchar(36) NOT NULL,
  `seat_label` varchar(10) NOT NULL,
  `seat_type` varchar(20) NOT NULL,
  `booking_id` varchar(36) NOT NULL,
  `ticket_type` enum('ADULT','STUDENT','SENIOR','COUPLE') DEFAULT NULL,
  `active_key` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_booking_seat_active` (`active_key`),
  KEY `idx_booking_seat_seat` (`seat_id`),
  KEY `FKmbi9ciapn0nvat63t0a8tv478` (`booking_id`),
  CONSTRAINT `FKmbi9ciapn0nvat63t0a8tv478` FOREIGN KEY (`booking_id`) REFERENCES `bookings` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `booking_seats` WRITE;
/*!40000 ALTER TABLE `booking_seats` DISABLE KEYS */;
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('225a85f5-2539-4785-94f6-364e764b90a4',95000,'df1615c6-c084-45a0-a130-7c219c0171c4','J6','VIP','df376cb5-00bc-4086-8af1-0b7defb4e840');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('2a7bb927-4c3c-45e0-8d8c-9e8e0269bda1',75000,'7c380d27-3a54-40d8-bc83-4d09294c4ff4','D7','NORMAL','b6809c44-a953-426a-926a-099b15853275');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('39dbfc98-dd00-437d-8814-7d7d5aa071cd',75000,'9d1ee8ee-8836-4596-bdd7-3f293203190b','A1','NORMAL','75f813eb-0dd7-4c92-8b74-dd156698ba9a');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('4b64d786-b551-4667-a1d0-0a424a4090b4',170000,'98eb05f1-a35a-4bfb-8a00-c101fcfbb453','K3','COUPLE','4d2b136f-86f1-4c91-b219-d797e4b8421c');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('74f27b88-c328-4be8-bab2-ae1c8d51e6d4',95000,'6a601ab0-ddb5-4ea4-8bd0-c626321549a8','J5','VIP','df376cb5-00bc-4086-8af1-0b7defb4e840');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('7f855d53-1293-4ecc-8e9e-184b64f28b69',95000,'0b2b1dfb-6aa8-43e1-8f96-fd5be9dbf20f','H5','VIP','4d2b136f-86f1-4c91-b219-d797e4b8421c');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('8e3d9712-9296-4c81-8c02-543796aa8aff',75000,'7fbef7bb-90c0-4dd8-9bdf-3ad1910c3d6d','A1','NORMAL','fb565faa-8d82-4e6a-888f-9179816227a4');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('a2a3e291-670e-4b7f-84ad-dd07d847a9e4',75000,'4f76a224-4945-40e5-a65b-af897d0a1f13','D8','NORMAL','b6809c44-a953-426a-926a-099b15853275');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('acdf4af6-f3a4-4ecd-9866-95a515a1b699',75000,'7acfcc8b-781d-4dd4-88a5-34853012686e','C4','NORMAL','df376cb5-00bc-4086-8af1-0b7defb4e840');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('afe3bf92-1bd1-48c7-8366-9c99c2b0f66c',75000,'67d812a2-2bff-4bbf-9a14-5dd2753bfecc','A2','NORMAL','fb565faa-8d82-4e6a-888f-9179816227a4');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('b666403f-bb8b-44e0-8fe0-c22f60556fef',75000,'b0b081c5-09a4-4f82-a44f-ff708d316b0d','A2','NORMAL','75f813eb-0dd7-4c92-8b74-dd156698ba9a');
INSERT INTO `booking_seats` (`id`, `price`, `seat_id`, `seat_label`, `seat_type`, `booking_id`) VALUES ('ce1858e6-30c2-4fdf-83f2-17fa7ffee522',75000,'4974d573-ac21-4b33-8fa1-1cb1e50368c0','G6','NORMAL','1bdafbc5-ed1b-440d-b2f9-cf8dd490cce4');
/*!40000 ALTER TABLE `booking_seats` ENABLE KEYS */;
UNLOCK TABLES;
DROP TABLE IF EXISTS `bookings`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bookings` (
  `id` varchar(36) NOT NULL,
  `cancel_reason` varchar(255) DEFAULT NULL,
  `cinema_name` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) DEFAULT NULL,
  `movie_id` varchar(36) DEFAULT NULL,
  `movie_poster_url` varchar(1000) DEFAULT NULL,
  `movie_title` varchar(255) DEFAULT NULL,
  `room_name` varchar(255) DEFAULT NULL,
  `showtime_id` varchar(36) NOT NULL,
  `start_time` datetime(6) DEFAULT NULL,
  `status` enum('CANCELLED','EXPIRED','PAID','PAYING','PENDING') NOT NULL,
  `total_price` bigint NOT NULL,
  `user_id` varchar(36) NOT NULL,
  `user_name` varchar(100) DEFAULT NULL,
  `paid_at` datetime(6) DEFAULT NULL,
  `payment_ref` varchar(64) DEFAULT NULL,
  `version` bigint NOT NULL DEFAULT '0',
  `cancelled_at` datetime(6) DEFAULT NULL,
  `confirm_source` varchar(20) DEFAULT NULL,
  `payment_txn_ref` varchar(40) DEFAULT NULL,
  `refund_reason` varchar(255) DEFAULT NULL,
  `refund_status` varchar(20) DEFAULT NULL,
  `refunded_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_booking_user` (`user_id`),
  KEY `idx_booking_showtime` (`showtime_id`),
  KEY `idx_booking_status_expires` (`status`,`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

LOCK TABLES `bookings` WRITE;
/*!40000 ALTER TABLE `bookings` DISABLE KEYS */;
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('1bdafbc5-ed1b-440d-b2f9-cf8dd490cce4','Hết thời gian giữ ghế','CineTicket Cầu Giấy','2026-12-07 04:46:18.453093',NULL,'edc39d81-93d6-488f-bb0e-913e44cfd6b3',NULL,'Cuộc Đua Tốc Độ','Phòng 2','e874cbd4-c950-48c1-9452-4e23b6301873','2026-12-07 22:00:00.000000','EXPIRED',75000,'5ed9c3e2-1faf-41a9-b53b-3ebd5912bde8');
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('4d2b136f-86f1-4c91-b219-d797e4b8421c','Khách hủy giữ ghế','CineTicket Cầu Giấy','2026-12-07 04:53:43.109785',NULL,'cf6b7c78-d675-4fc5-a009-45af2e0d227b',NULL,'Thám Tử Sương Mù','Phòng 2','5b523308-841e-4b73-b55e-99497d7aa2da','2026-12-07 19:00:00.000000','CANCELLED',265000,'f0830d53-4f69-4ccd-9d4e-ff9eb0e9a731');
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('75f813eb-0dd7-4c92-8b74-dd156698ba9a','Đã chọn lại ghế','CineTicket Cầu Giấy','2026-12-06 19:15:07.976674',NULL,'cf6b7c78-d675-4fc5-a009-45af2e0d227b',NULL,'Thám Tử Sương Mù','Phòng 2','5b523308-841e-4b73-b55e-99497d7aa2da','2026-12-07 19:00:00.000000','CANCELLED',150000,'2f948925-9cbf-46b2-98e4-32a8260032d9');
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('b6809c44-a953-426a-926a-099b15853275','Khách hủy giữ ghế','CineTicket Cầu Giấy','2026-12-07 04:34:28.515502',NULL,'cf6b7c78-d675-4fc5-a009-45af2e0d227b',NULL,'Thám Tử Sương Mù','Phòng 2','bc9bcebe-5c69-4495-82bd-b6ea0aa3be80','2026-12-08 16:00:00.000000','CANCELLED',150000,'5ed9c3e2-1faf-41a9-b53b-3ebd5912bde8');
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('df376cb5-00bc-4086-8af1-0b7defb4e840','Khách hủy giữ ghế','CineTicket Cầu Giấy','2026-12-06 19:17:11.400299',NULL,'cf6b7c78-d675-4fc5-a009-45af2e0d227b',NULL,'Thám Tử Sương Mù','Phòng 2','5b523308-841e-4b73-b55e-99497d7aa2da','2026-12-07 19:00:00.000000','CANCELLED',265000,'2f948925-9cbf-46b2-98e4-32a8260032d9');
INSERT INTO `bookings` (`id`, `cancel_reason`, `cinema_name`, `created_at`, `expires_at`, `movie_id`, `movie_poster_url`, `movie_title`, `room_name`, `showtime_id`, `start_time`, `status`, `total_price`, `user_id`) VALUES ('fb565faa-8d82-4e6a-888f-9179816227a4','Khách hủy giữ ghế','CineTicket Cầu Giấy','2026-12-07 04:32:16.569896',NULL,'cf6b7c78-d675-4fc5-a009-45af2e0d227b',NULL,'Thám Tử Sương Mù','Phòng 1','1bab8326-7f2e-4284-b42c-aaa439ed5f56','2026-12-10 19:00:00.000000','CANCELLED',150000,'bd8e92bf-3f57-4506-b6e1-9acadd11eb0b');
/*!40000 ALTER TABLE `bookings` ENABLE KEYS */;
UNLOCK TABLES;
UPDATE `bookings` b JOIN `auth_db`.`users` u ON u.`id` = b.`user_id` COLLATE utf8mb4_unicode_ci SET b.`user_name` = u.`user_name` WHERE b.`user_name` IS NULL;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

