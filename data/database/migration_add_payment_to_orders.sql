-- =====================================================================
-- Migration: thêm payment_method và transaction_code vào bảng orders
-- Chạy 1 lần trên database đang có dữ liệu (ví dụ: cellphoneS).
-- Database tạo mới từ db.sql thì KHÔNG cần chạy file này.
-- =====================================================================

-- MySQL Workbench bật "safe updates" sẽ chặn UPDATE không lọc theo khóa chính
SET SQL_SAFE_UPDATES = 0;

-- 1) Thêm 2 cột mới
--    payment_method : COD | MOCK_CARD | BANK_TRANSFER (đơn cũ mặc định là COD)
--    transaction_code: mã giao dịch thẻ hoặc nội dung chuyển khoản, NULL với COD
ALTER TABLE `orders`
    ADD COLUMN `payment_method` VARCHAR(20) NOT NULL DEFAULT 'COD' AFTER `address`,
    ADD COLUMN `transaction_code` VARCHAR(50) NULL DEFAULT NULL AFTER `payment_method`;

-- 2) Chuyển dữ liệu cũ: trước đây thông tin thanh toán bị nối vào cột address theo dạng
--    "<địa chỉ> | Thanh toán: <nhãn> | Mã GD: <mã>"  hoặc  "... | Nội dung CK: <nội dung>"
UPDATE `orders`
SET `payment_method` = 'MOCK_CARD'
WHERE `address` LIKE '%| Thanh toán: Thẻ thanh toán%';

UPDATE `orders`
SET `payment_method` = 'BANK_TRANSFER'
WHERE `address` LIKE '%| Thanh toán: Chuyển khoản ngân hàng%';

UPDATE `orders`
SET `transaction_code` = LEFT(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(`address`, '| Mã GD:', -1), '|', 1)), 50)
WHERE `address` LIKE '%| Mã GD:%';

UPDATE `orders`
SET `transaction_code` = LEFT(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(`address`, '| Nội dung CK:', -1), '|', 1)), 50)
WHERE `address` LIKE '%| Nội dung CK:%';

-- 3) Trả cột address về đúng là địa chỉ (bỏ phần " | Thanh toán: ..." phía sau)
UPDATE `orders`
SET `address` = TRIM(SUBSTRING_INDEX(`address`, ' | Thanh toán:', 1))
WHERE `address` LIKE '% | Thanh toán:%';

-- 4) Index phục vụ lọc/báo cáo theo phương thức và tra cứu mã giao dịch
CREATE INDEX `idx_orders_payment_method` ON `orders` (`payment_method`);
CREATE INDEX `idx_orders_transaction_code` ON `orders` (`transaction_code`);

SET SQL_SAFE_UPDATES = 1;
