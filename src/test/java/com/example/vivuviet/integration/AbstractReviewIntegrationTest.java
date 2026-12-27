package com.example.vivuviet.integration;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lớp nền cho các test thêm khi sửa lỗi DR. phone7() gốc đổi mọi chữ cái của UUID thành số 7 nên hay sinh trùng
 * số điện thoại (uk_users_phone) khi nhiều test dùng chung database. Ở đây dùng số đếm để không bao giờ trùng nhau.
 */
abstract class AbstractReviewIntegrationTest extends AbstractPostgresIntegrationTest {

    private static final AtomicInteger PHONE = new AtomicInteger();

    @Override
    protected String phone7() {
        return "%07d".formatted(PHONE.incrementAndGet());
    }
}
