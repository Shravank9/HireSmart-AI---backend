-- Production Seed Data for HireSmart AI (Single Admin)
INSERT IGNORE INTO users (id, email, password_hash, full_name, role, is_verified, status) VALUES
(1, 'hiresmartai22@gmail.com', '$2a$10$L2NfG3KRDLtWt5p1qcs48.dbqwWrtZ1QTbPpYop/XYSHfWdFH9jUK', 'HireSmart Admin', 'ADMIN', TRUE, 'ACTIVE');
