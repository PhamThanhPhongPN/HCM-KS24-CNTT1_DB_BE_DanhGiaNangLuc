package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookingApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void datVeHopLe_tinhGiamGiaGoldVaTruGhe() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 2 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2))
                .andExpect(jsonPath("$.showtimeId").value(9))
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.totalAmount").value(160000))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentRef").isNotEmpty())
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        Integer remaining9 = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 9", Integer.class);
        assertEquals(98, remaining9);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 1, "showtimeId": 3, "quantity": 1 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(71250))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        Integer remaining3 = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 3", Integer.class);
        assertEquals(41, remaining3);
    }

    @Test
    void datVeLoiValidationVaKhongTimThay() throws Exception {
        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9, "quantity": 6 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details", hasSize(1)));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 9999, "showtimeId": 9, "quantity": 1 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 9999, "quantity": 1 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void datVeKhongDuGhe_tra409VaGiuNguyenDuLieu() throws Exception {
        Integer countBefore = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bookings", Integer.class);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 10, "quantity": 1 }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        Integer remaining10 = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 10", Integer.class);
        Integer countAfter = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM bookings", Integer.class);
        assertEquals(0, remaining10);
        assertEquals(countBefore, countAfter);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 7, "quantity": 5 }
                                """))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 7, "quantity": 4 }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("NOT_ENOUGH_SEATS"));

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 7, "quantity": 3 }
                                """))
                .andExpect(status().isCreated());

        Integer remaining7 = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 7", Integer.class);
        assertEquals(0, remaining7);
    }

    @Test
    void thanhToanBiTuChoi_tra402VaHoanTacDuLieu() throws Exception {
        Integer seatsBefore = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 14", Integer.class);
        Integer confirmedBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'", Integer.class);

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "customerId": 2, "showtimeId": 14, "quantity": 5 }
                                """))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.status").value(402))
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        Integer seatsAfter = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 14", Integer.class);
        Integer confirmedAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'", Integer.class);

        assertEquals(seatsBefore, seatsAfter);
        assertEquals(confirmedBefore, confirmedAfter);
    }

    @Test
    void huyVeConfirmed_traLaiGheVaChanHuyLai() throws Exception {
        Integer seatsBefore = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 1", Integer.class);

        mvc.perform(post("/api/bookings/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        Integer seatsAfter = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 1", Integer.class);
        assertEquals(seatsBefore + 2, seatsAfter);

        mvc.perform(post("/api/bookings/1/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));

        mvc.perform(post("/api/bookings/9999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void rangBuocDbChanSoGheAm() {
        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("UPDATE showtimes SET available_seats = -1 WHERE id = 1"));
    }

    @Test
    void datVeDongThoiNhieuLuongVaoMotSuat_khongBanVuot() throws Exception {
        int threads = 12;
        Integer initialSeats = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 7", Integer.class);
        Integer confirmedSeatsBefore = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = 7 AND status = 'CONFIRMED'",
                Integer.class);

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Callable<Integer> task = () -> {
                ready.countDown();
                start.await();
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        { "customerId": 2, "showtimeId": 7, "quantity": 2 }
                                        """))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();

        int okCount = 0;
        int conflictCount = 0;
        for (Future<Integer> f : futures) {
            int code = f.get();
            if (code == 201) {
                okCount++;
            } else if (code == 409) {
                conflictCount++;
            } else {
                fail("Unexpected status code: " + code);
            }
        }
        pool.shutdown();

        Integer remainingSeats = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 7", Integer.class);
        Integer confirmedSeatsAfter = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = 7 AND status = 'CONFIRMED'",
                Integer.class);
        Integer missingPaymentRef = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 7 AND status = 'CONFIRMED' AND payment_ref IS NULL",
                Integer.class);

        assertEquals(4, okCount);
        assertEquals(8, conflictCount);
        assertEquals(0, remainingSeats);
        assertEquals(initialSeats, remainingSeats + (confirmedSeatsAfter - confirmedSeatsBefore));
        assertEquals(0, missingPaymentRef);
    }

    @Test
    void datVeDongThoiLanThanhToanLoi_duLieuVaMaTraVeDung() throws Exception {
        jdbcTemplate.update("UPDATE showtimes SET available_seats = 6 WHERE id = 14");

        int totalThreads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(totalThreads);
        CountDownLatch ready = new CountDownLatch(totalThreads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < totalThreads; i++) {
            final int qty = (i % 2 == 0) ? 5 : 2;
            Callable<Integer> task = () -> {
                ready.countDown();
                start.await();
                String body = "{ \"customerId\": 2, \"showtimeId\": 14, \"quantity\": " + qty + " }";
                return mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();

        int createdCount = 0;
        int paymentFailedCount = 0;
        int notEnoughSeatsCount = 0;
        for (Future<Integer> f : futures) {
            int code = f.get();
            if (code == 201) {
                createdCount++;
            } else if (code == 402) {
                paymentFailedCount++;
            } else if (code == 409) {
                notEnoughSeatsCount++;
            } else {
                fail("Unexpected status code: " + code);
            }
        }
        pool.shutdown();

        Integer remainingSeats = jdbcTemplate.queryForObject(
                "SELECT available_seats FROM showtimes WHERE id = 14", Integer.class);
        Integer confirmedSeats = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED'",
                Integer.class);
        Integer missingPaymentRef = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bookings WHERE showtime_id = 14 AND status = 'CONFIRMED' AND payment_ref IS NULL",
                Integer.class);

        assertEquals(3, createdCount);
        assertEquals(totalThreads, createdCount + paymentFailedCount + notEnoughSeatsCount);
        assertEquals(0, remainingSeats);
        assertEquals(6, remainingSeats + confirmedSeats);
        assertEquals(0, missingPaymentRef);
    }
}
