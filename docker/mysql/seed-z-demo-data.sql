SET NAMES utf8mb4;

UPDATE auth_db.users SET created_at = '2026-09-01 08:00:00' WHERE created_at IS NULL;

INSERT IGNORE INTO catalog_db.movies (id, title, genre, duration, release_date, country, language, age_rating, director, actors, description, poster_url, trailer_url, status) VALUES
('d0000000-0000-4000-8000-000000000001', 'Vùng Đất Băng Giá', 'Hoạt hình, Phiêu lưu', 98, '2026-08-28', 'Mỹ', 'Lồng tiếng', 'P', 'Đang cập nhật', 'Đang cập nhật', 'Hai chị em lên đường tìm lại mùa xuân cho vương quốc bị phủ băng.', '/posters/vung-dat-bang-gia.jpg', NULL, 'ENDED'),
('d0000000-0000-4000-8000-000000000002', 'Biển Lặng', 'Tâm lý, Gia đình', 112, '2026-09-04', 'Việt Nam', 'Tiếng Việt', 'T13', 'Đang cập nhật', 'Đang cập nhật', 'Người cha ngư dân và cậu con trai hàn gắn sau nhiều năm xa cách.', '/posters/bien-lang.jpg', NULL, 'ENDED'),
('d0000000-0000-4000-8000-000000000003', 'Đêm Săn Mồi', 'Kinh dị', 101, '2026-09-18', 'Hàn Quốc', 'Phụ đề', 'T18', 'Đang cập nhật', 'Đang cập nhật', 'Nhóm bạn mắc kẹt trong khu nghỉ dưỡng bỏ hoang và thứ đang săn họ trong bóng tối.', '/posters/dem-san-moi.jpg', NULL, 'ENDED'),
('d0000000-0000-4000-8000-000000000004', 'Siêu Anh Hùng Phố Núi', 'Hành động, Hài', 128, '2026-10-09', 'Việt Nam', 'Tiếng Việt', 'T13', 'Đang cập nhật', 'Đang cập nhật', 'Anh shipper Đà Lạt bất ngờ có siêu năng lực và phải bảo vệ thành phố sương mù.', '/posters/sieu-anh-hung-pho-nui.jpg', NULL, 'ENDED'),
('d0000000-0000-4000-8000-000000000005', 'Hẹn Em Mùa Thu', 'Lãng mạn', 107, '2026-10-23', 'Việt Nam', 'Tiếng Việt', 'T16', 'Đang cập nhật', 'Đang cập nhật', 'Chuyện tình hai người trẻ gặp lại nhau sau mười năm ở Hà Nội mùa lá rụng.', '/posters/hen-em-mua-thu.jpg', NULL, 'ENDED');

DROP TABLE IF EXISTS booking_db.demo_movie;
CREATE TABLE booking_db.demo_movie (
  movie_id varchar(36) COLLATE utf8mb4_unicode_ci PRIMARY KEY,
  first_day date NOT NULL,
  last_day date NOT NULL,
  demand double NOT NULL,
  alloc double NOT NULL
);
INSERT INTO booking_db.demo_movie (movie_id, first_day, last_day, demand, alloc)
SELECT m.id, GREATEST(m.release_date, '2026-09-07'),
       CASE m.title
         WHEN 'Vùng Đất Băng Giá' THEN '2026-10-15'
         WHEN 'Biển Lặng' THEN '2026-10-22'
         WHEN 'Đêm Săn Mồi' THEN '2026-11-12'
         WHEN 'Siêu Anh Hùng Phố Núi' THEN '2026-12-03'
         WHEN 'Hẹn Em Mùa Thu' THEN '2026-11-30'
         ELSE '2026-12-03' END,
       CASE m.title
         WHEN 'Vùng Đất Băng Giá' THEN 0.62
         WHEN 'Biển Lặng' THEN 0.45
         WHEN 'Đêm Săn Mồi' THEN 0.78
         WHEN 'Siêu Anh Hùng Phố Núi' THEN 0.92
         WHEN 'Hẹn Em Mùa Thu' THEN 0.26
         WHEN 'Hành Tinh Cuối Cùng' THEN 0.74
         WHEN 'Bóng Ma Phố Cổ' THEN 0.6
         WHEN 'Mèo Mun Phiêu Lưu Ký' THEN 0.55
         WHEN 'Cuộc Đua Tốc Độ' THEN 0.9
         WHEN 'Mùa Hè Năm Ấy' THEN 0.38
         WHEN 'Thám Tử Sương Mù' THEN 0.66
         ELSE 0.5 END,
       CASE m.title
         WHEN 'Hẹn Em Mùa Thu' THEN 1.6
         WHEN 'Cuộc Đua Tốc Độ' THEN 0.55
         WHEN 'Siêu Anh Hùng Phố Núi' THEN 0.8
         WHEN 'Mùa Hè Năm Ấy' THEN 1.3
         ELSE 1 END
FROM catalog_db.movies m
WHERE m.release_date IS NOT NULL AND m.release_date <= '2026-12-03';

DROP TABLE IF EXISTS booking_db.demo_user;
CREATE TABLE booking_db.demo_user (
  rn int AUTO_INCREMENT PRIMARY KEY,
  id varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  user_name varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  created_at datetime NOT NULL,
  KEY idx_demo_user_created (created_at)
);

DROP TABLE IF EXISTS booking_db.demo_pick;
CREATE TABLE booking_db.demo_pick (
  rn int PRIMARY KEY,
  seat_id varchar(36) NOT NULL,
  seat_label varchar(10) NOT NULL,
  seat_type varchar(20) NOT NULL,
  ticket_type varchar(20) NULL
);

DROP PROCEDURE IF EXISTS booking_db.demo_sell;
DROP PROCEDURE IF EXISTS booking_db.demo_generate;
DELIMITER $$
CREATE PROCEDURE booking_db.demo_sell(
  IN p_sid varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci,
  IN p_room varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci,
  IN p_room_name varchar(50) CHARACTER SET utf8mb4,
  IN p_cinema varchar(255) CHARACTER SET utf8mb4,
  IN p_seats INT,
  IN p_movie varchar(36) CHARACTER SET utf8mb4,
  IN p_title varchar(255) CHARACTER SET utf8mb4,
  IN p_poster varchar(1000) CHARACTER SET utf8mb4,
  IN p_demand DOUBLE,
  IN p_release DATE,
  IN p_start DATETIME,
  IN p_price BIGINT,
  IN p_presale DOUBLE)
BEGIN
  DECLARE v_slot INT;
  DECLARE v_weekend BOOLEAN;
  DECLARE v_occ DOUBLE;
  DECLARE v_target INT;
  DECLARE v_eligible INT;
  DECLARE k INT DEFAULT 1;
  DECLARE g INT;
  DECLARE v_pick INT;
  DECLARE r DOUBLE;
  DECLARE v_bid varchar(36);
  DECLARE v_uid varchar(36);
  DECLARE v_uname varchar(100);
  DECLARE v_created DATETIME;
  DECLARE v_age INT;

  SET v_slot = CASE WHEN HOUR(p_start) < 12 THEN 1 WHEN HOUR(p_start) < 17 THEN 2 ELSE 3 END;
  SET v_weekend = DAYOFWEEK(p_start) IN (1, 7);
  SET v_age = DATEDIFF(p_start, IFNULL(p_release, DATE(p_start)));
  SET v_occ = p_demand
      * ELT(v_slot, 0.45, 0.72, 1.08)
      * IF(v_weekend, 1.3, 1)
      * CASE WHEN p_cinema LIKE '%Quận 1%' THEN 1.15 WHEN p_cinema LIKE '%Thủ Đức%' THEN 0.7 ELSE 0.95 END
      * IF(v_age < 10, 1.12, GREATEST(0.4, 1.12 - (v_age - 10) * 0.011))
      * (0.8 + RAND() * 0.4) * p_presale;
  SET v_occ = LEAST(0.97, GREATEST(0.02, v_occ));
  SET v_target = ROUND(p_seats * v_occ);

  DELETE FROM booking_db.demo_pick;
  INSERT INTO booking_db.demo_pick (rn, seat_id, seat_label, seat_type)
  SELECT x.rn, x.id, x.seat_label, x.seat_type
  FROM (SELECT ROW_NUMBER() OVER (ORDER BY RAND()) AS rn, id, seat_label, seat_type
        FROM catalog_db.seats WHERE room_id = p_room) x
  WHERE x.rn <= v_target;
  UPDATE booking_db.demo_pick
  SET ticket_type = CASE
      WHEN seat_type = 'COUPLE' THEN 'COUPLE'
      WHEN RAND() < IF(v_slot = 1, 0.22, 0.05) THEN 'SENIOR'
      WHEN RAND() < IF(v_slot = 2 AND NOT v_weekend, 0.48, 0.24) THEN 'STUDENT'
      ELSE 'ADULT' END;

  SELECT COUNT(*) INTO v_eligible FROM booking_db.demo_user
  WHERE created_at < LEAST(p_start - INTERVAL 1 HOUR, NOW());
  IF v_eligible = 0 THEN SET v_eligible = 5; END IF;

  WHILE k <= v_target DO
    SET r = RAND();
    SET g = CASE WHEN r < 0.22 THEN 1 WHEN r < 0.72 THEN 2 WHEN r < 0.86 THEN 3 ELSE 4 END;
    SET v_pick = 1 + FLOOR(POW(RAND(), 1.7) * v_eligible);
    SELECT id, user_name INTO v_uid, v_uname FROM booking_db.demo_user WHERE rn = v_pick;
    SET v_created = p_start - INTERVAL FLOOR(10 + RAND() * 4300) MINUTE;
    IF v_created > NOW() THEN SET v_created = NOW() - INTERVAL FLOOR(5 + RAND() * 2000) MINUTE; END IF;
    SET v_bid = UUID();
    INSERT INTO booking_db.bookings (id, cancel_reason, cinema_name, created_at, expires_at, movie_id, movie_poster_url,
                                     movie_title, room_name, showtime_id, start_time, status, total_price, user_id, user_name,
                                     paid_at, payment_ref)
    VALUES (v_bid, NULL, p_cinema, v_created, NULL, p_movie, p_poster,
            p_title, p_room_name, p_sid, p_start, 'PAID', 0, v_uid, v_uname,
            v_created + INTERVAL 3 MINUTE, CONCAT('DEMO-', UPPER(LEFT(v_bid, 8))));
    INSERT INTO booking_db.booking_seats (id, price, seat_id, seat_label, seat_type, booking_id, ticket_type, active_key)
    SELECT UUID(),
           CASE ticket_type
             WHEN 'COUPLE' THEN p_price * 2 + 20000
             ELSE p_price + IF(seat_type = 'VIP', 20000, 0)
                  - CASE ticket_type WHEN 'STUDENT' THEN 10000 WHEN 'SENIOR' THEN 15000 ELSE 0 END
           END,
           seat_id, seat_label, seat_type, v_bid, ticket_type, CONCAT(p_sid, ':', seat_id)
    FROM booking_db.demo_pick WHERE rn BETWEEN k AND k + g - 1;
    SET k = k + g;
  END WHILE;
END$$

CREATE PROCEDURE booking_db.demo_generate()
BEGIN
  DECLARE total_users INT DEFAULT 6000;
  DECLARE i INT DEFAULT 1;
  DECLARE n INT;
  DECLARE d DATE DEFAULT '2026-09-07';
  DECLARE slot_no INT;
  DECLARE room_no INT;
  DECLARE room_count INT;
  DECLARE v_room varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  DECLARE v_room_name varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  DECLARE v_cinema varchar(255) CHARACTER SET utf8mb4;
  DECLARE v_movie varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  DECLARE v_title varchar(255) CHARACTER SET utf8mb4;
  DECLARE v_poster varchar(1000) CHARACTER SET utf8mb4;
  DECLARE v_duration INT;
  DECLARE v_demand DOUBLE;
  DECLARE v_release DATE;
  DECLARE v_sid varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  DECLARE v_start DATETIME;
  DECLARE v_price BIGINT;
  DECLARE v_seats INT;
  DECLARE v_created DATETIME;

  START TRANSACTION;
  WHILE i <= total_users DO
    SET v_created = TIMESTAMP('2026-09-01') + INTERVAL FLOOR(95.4 * 86400 * SQRT((i - RAND()) / total_users)) SECOND;
    INSERT INTO auth_db.users (id, email, email_verified, password, role, user_name, created_at)
    VALUES (UUID(), CONCAT('khach', LPAD(i, 4, '0'), '@demo.cineticket.vn'), b'1',
            '$2a$10$CE99J/1Elhlaypnua.cYSuW.MZAXhWZpWn6xJgF3t8VXNVAltyWy6', 'USER', CONCAT('khach', LPAD(i, 4, '0')), v_created);
    SET i = i + 1;
  END WHILE;
  COMMIT;

  INSERT INTO booking_db.demo_user (id, user_name, created_at)
  SELECT id, user_name, created_at FROM auth_db.users WHERE user_name LIKE 'khach%' ORDER BY created_at;

  DROP TEMPORARY TABLE IF EXISTS demo_room;
  CREATE TEMPORARY TABLE demo_room (
    rn int AUTO_INCREMENT PRIMARY KEY,
    room_id varchar(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci, room_name varchar(50), cinema_name varchar(255), seats int
  );
  INSERT INTO demo_room (room_id, room_name, cinema_name, seats)
  SELECT r.id, r.name, c.name, (SELECT COUNT(*) FROM catalog_db.seats s WHERE s.room_id = r.id)
  FROM catalog_db.rooms r JOIN catalog_db.cinemas c ON c.id = r.cinema_id
  ORDER BY c.name, r.name;
  SELECT COUNT(*) INTO room_count FROM demo_room;

  WHILE d <= '2026-12-03' DO
    START TRANSACTION;
    SET room_no = 1;
    WHILE room_no <= room_count DO
      SELECT room_id, room_name, cinema_name, seats INTO v_room, v_room_name, v_cinema, v_seats
      FROM demo_room WHERE rn = room_no;
      SET slot_no = 1;
      WHILE slot_no <= 3 DO
        SET v_movie = NULL;
        SELECT dm.movie_id, dm.demand, m.title, m.poster_url, m.duration, m.release_date
          INTO v_movie, v_demand, v_title, v_poster, v_duration, v_release
        FROM booking_db.demo_movie dm JOIN catalog_db.movies m ON m.id = dm.movie_id
        WHERE d BETWEEN dm.first_day AND dm.last_day
        ORDER BY -LN(1 - RAND()) / dm.alloc LIMIT 1;

        IF v_movie IS NOT NULL THEN
          SET v_sid = UUID();
          SET v_start = TIMESTAMP(d, ELT(slot_no, '09:30:00', '14:00:00', '19:30:00'));
          SET v_price = IF(DAYOFWEEK(d) IN (1, 7), 85000, 75000);
          INSERT INTO catalog_db.showtimes (id, base_price, start_time, end_time, status, movie_id, room_id, format)
          VALUES (v_sid, v_price, v_start, v_start + INTERVAL (v_duration + 15) MINUTE, 'SCHEDULED', v_movie, v_room,
                  IF(v_room_name = 'Phòng 2' AND RAND() < 0.3, '3D', '2D'));
          CALL booking_db.demo_sell(v_sid, v_room, v_room_name, v_cinema, v_seats, v_movie, v_title, v_poster,
                                    v_demand, v_release, v_start, v_price, 1);
        END IF;
        SET slot_no = slot_no + 1;
      END WHILE;
      SET room_no = room_no + 1;
    END WHILE;
    COMMIT;
    SET d = d + INTERVAL 1 DAY;
  END WHILE;

  DROP TEMPORARY TABLE IF EXISTS demo_existing;
  CREATE TEMPORARY TABLE demo_existing (
    rn int AUTO_INCREMENT PRIMARY KEY,
    showtime_id varchar(36), room_id varchar(36), room_name varchar(50), cinema_name varchar(255), seats int,
    movie_id varchar(36), title varchar(255), poster varchar(1000), demand double, release_date date,
    start_time datetime, price bigint
  );
  INSERT INTO demo_existing (showtime_id, room_id, room_name, cinema_name, seats, movie_id, title, poster, demand,
                             release_date, start_time, price)
  SELECT s.id, s.room_id, dr.room_name, dr.cinema_name, dr.seats, m.id, m.title, m.poster_url, IFNULL(dm.demand, 0.5),
         m.release_date, s.start_time, s.base_price
  FROM catalog_db.showtimes s
  JOIN catalog_db.movies m ON m.id = s.movie_id
  JOIN demo_room dr ON dr.room_id = s.room_id COLLATE utf8mb4_unicode_ci
  LEFT JOIN booking_db.demo_movie dm ON dm.movie_id = s.movie_id
  WHERE s.start_time >= '2026-12-04' AND s.start_time < NOW() + INTERVAL 7 DAY AND s.status = 'SCHEDULED'
    AND NOT EXISTS (SELECT 1 FROM booking_db.bookings b WHERE b.showtime_id = s.id COLLATE utf8mb4_unicode_ci AND b.status = 'PAID')
  ORDER BY s.start_time;
  SELECT COUNT(*) INTO n FROM demo_existing;

  START TRANSACTION;
  SET i = 1;
  WHILE i <= n DO
    SELECT showtime_id, room_id, room_name, cinema_name, seats, movie_id, title, poster, demand, release_date, start_time, price
      INTO v_sid, v_room, v_room_name, v_cinema, v_seats, v_movie, v_title, v_poster, v_demand, v_release, v_start, v_price
    FROM demo_existing WHERE rn = i;
    CALL booking_db.demo_sell(v_sid, v_room, v_room_name, v_cinema, v_seats, v_movie, v_title, v_poster,
                              v_demand, v_release, v_start, v_price,
                              IF(v_start <= NOW(), 1, GREATEST(0.08, 0.55 - DATEDIFF(v_start, NOW()) * 0.08)));
    SET i = i + 1;
  END WHILE;
  COMMIT;

  UPDATE booking_db.bookings b
  JOIN (SELECT booking_id, SUM(price) AS total FROM booking_db.booking_seats GROUP BY booking_id) x ON x.booking_id = b.id
  SET b.total_price = x.total
  WHERE b.status = 'PAID' AND b.total_price = 0;

  DROP TEMPORARY TABLE IF EXISTS demo_existing;
  DROP TEMPORARY TABLE IF EXISTS demo_room;
END$$
DELIMITER ;

CALL booking_db.demo_generate();

DROP PROCEDURE IF EXISTS booking_db.demo_generate;
DROP PROCEDURE IF EXISTS booking_db.demo_sell;
DROP TABLE IF EXISTS booking_db.demo_pick;
DROP TABLE IF EXISTS booking_db.demo_user;
DROP TABLE IF EXISTS booking_db.demo_movie;
