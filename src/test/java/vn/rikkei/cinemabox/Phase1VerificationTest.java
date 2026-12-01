package vn.rikkei.cinemabox;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
class Phase1VerificationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String readSql(String relativePath) throws Exception {
        return Files.readString(Path.of(relativePath), StandardCharsets.UTF_8);
    }

    private List<String> getColumnLabels(String sql) {
        return jdbcTemplate.query(sql, rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<String> cols = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                cols.add(md.getColumnLabel(i).toLowerCase());
            }
            return cols;
        });
    }

    @Test
    void sqlI1_phimTuoiLon() throws Exception {
        String sql = readSql("sql/intern/i1_phim_tuoi_lon.sql");
        assertEquals(List.of("title", "age_rating", "duration_min"), getColumnLabels(sql));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(3, rows.size());
        assertEquals("Ngôi Nhà Trong Sương", rows.get(0).get("TITLE"));
        assertEquals("T18", rows.get(0).get("AGE_RATING"));
        assertEquals("Hành Tinh Cát Đỏ", rows.get(1).get("TITLE"));
        assertEquals("T16", rows.get(1).get("AGE_RATING"));
        assertEquals("Mật Mã Biển Đông", rows.get(2).get("TITLE"));
        assertEquals("T16", rows.get(2).get("AGE_RATING"));
    }

    @Test
    void sqlI2_suatPhimHanhDong() throws Exception {
        String sql = readSql("sql/intern/i2_suat_phim_hanh_dong.sql");
        assertEquals(List.of("title", "room_name", "start_time"), getColumnLabels(sql));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(7, rows.size());
        assertEquals("Mật Mã Biển Đông", rows.get(0).get("TITLE"));
        assertEquals("Phòng 2", rows.get(0).get("ROOM_NAME"));
        assertEquals("Hành Tinh Cát Đỏ", rows.get(6).get("TITLE"));
    }

    @Test
    void sqlI3_veNgay0512() throws Exception {
        String sql = readSql("sql/intern/i3_ve_ngay_05_12.sql");
        assertEquals(List.of("booking_id", "full_name", "title", "start_time", "quantity"), getColumnLabels(sql));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(8, rows.size());
        assertEquals(13L, ((Number) rows.get(0).get("BOOKING_ID")).longValue());
        assertEquals(2L, ((Number) rows.get(1).get("BOOKING_ID")).longValue());
        assertEquals(12L, ((Number) rows.get(2).get("BOOKING_ID")).longValue());
        assertEquals(5L, ((Number) rows.get(3).get("BOOKING_ID")).longValue());
        assertEquals(6L, ((Number) rows.get(4).get("BOOKING_ID")).longValue());
    }

    @Test
    void sqlF1_refundsTableConstraints() throws Exception {
        String sql = readSql("sql/fresher/f1_refunds.sql");
        jdbcTemplate.execute(sql);

        jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (1, 100000, 'Khách bận')");
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT * FROM refunds WHERE booking_id = 1");
        assertNotNull(row.get("ID"));
        assertEquals("PENDING", row.get("STATUS"));
        assertNotNull(row.get("CREATED_AT"));

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (1, 50000, 'Trùng')"));

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (9999, 50000, 'Không tồn tại')"));

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (2, 0, 'Zero')"));
        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (2, -100, 'Negative')"));

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason, status) VALUES (2, 50000, 'Sai', 'INVALID')"));

        String longReason = "a".repeat(201);
        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (2, 50000, ?)", longReason));

        assertThrows(DataAccessException.class, () ->
                jdbcTemplate.update("INSERT INTO refunds (booking_id, amount, reason) VALUES (2, 50000, NULL)"));
    }

    @Test
    void sqlF2_doanhThuTheoNgay() throws Exception {
        String sql = readSql("sql/fresher/f2_doanh_thu_theo_ngay.sql");
        assertEquals(List.of("ngay", "so_luot_dat", "doanh_thu"), getColumnLabels(sql));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(3, rows.size());
        assertEquals(Date.valueOf("2026-12-04"), rows.get(0).get("NGAY"));
        assertEquals(4L, ((Number) rows.get(0).get("SO_LUOT_DAT")).longValue());
        assertEquals(1331000L, ((Number) rows.get(0).get("DOANH_THU")).longValue());
        assertEquals(Date.valueOf("2026-12-05"), rows.get(1).get("NGAY"));
        assertEquals(8L, ((Number) rows.get(1).get("SO_LUOT_DAT")).longValue());
        assertEquals(Date.valueOf("2026-12-06"), rows.get(2).get("NGAY"));
        assertEquals(1L, ((Number) rows.get(2).get("SO_LUOT_DAT")).longValue());
    }

    @Test
    void sqlF3_phongNhieuSuat() throws Exception {
        String sql = readSql("sql/fresher/f3_phong_nhieu_suat.sql");
        assertEquals(List.of("room_name", "so_suat", "tong_ghe_trong"), getColumnLabels(sql));
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        assertEquals(4, rows.size());
        assertEquals("Phòng 1", rows.get(0).get("ROOM_NAME"));
        assertEquals(4L, ((Number) rows.get(0).get("SO_SUAT")).longValue());
        assertEquals(199L, ((Number) rows.get(0).get("TONG_GHE_TRONG")).longValue());
        assertEquals("Phòng IMAX", rows.get(1).get("ROOM_NAME"));
        assertEquals(4L, ((Number) rows.get(1).get("SO_SUAT")).longValue());
        assertEquals(148L, ((Number) rows.get(1).get("TONG_GHE_TRONG")).longValue());
    }

    @Test
    void apiMovieShowtimes_validEmptyAndNotFound() throws Exception {
        mvc.perform(get("/api/movies/1/showtimes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].roomName").value("Phòng IMAX"))
                .andExpect(jsonPath("$[0].startTime").value("2026-12-04T19:00:00"))
                .andExpect(jsonPath("$[0].price").value(120000))
                .andExpect(jsonPath("$[0].availableSeats").value(35))
                .andExpect(jsonPath("$[1].id").value(4))
                .andExpect(jsonPath("$[1].startTime").value("2026-12-05T14:00:00"));

        mvc.perform(get("/api/movies/9/showtimes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/api/movies/9999/showtimes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test
    void apiCustomer_createGetListValidationAndErrors() throws Exception {
        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Trần Thị Thu",
                                  "email": "thu.tran@example.com",
                                  "phone": "0912345678"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.fullName").value("Trần Thị Thu"))
                .andExpect(jsonPath("$.email").value("thu.tran@example.com"))
                .andExpect(jsonPath("$.phone").value("0912345678"))
                .andExpect(jsonPath("$.memberLevel").value("STANDARD"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());

        mvc.perform(get("/api/customers/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("thu.tran@example.com"));

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Khác",
                                  "email": "thu.tran@example.com"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "   ",
                                  "email": "not-an-email",
                                  "phone": "0212345678",
                                  "memberLevel": "VIP"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[*].field",
                        containsInAnyOrder("fullName", "email", "phone", "memberLevel")));

        mvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/customers/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        mvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(6)))
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(6))
                .andExpect(jsonPath("$.totalElements").value(9))
                .andExpect(jsonPath("$.totalPages").value(2));

        mvc.perform(get("/api/customers?memberLevel=GOLD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));

        mvc.perform(get("/api/customers?page=10&size=6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(9));

        mvc.perform(get("/api/customers?page=-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        mvc.perform(get("/api/customers?size=26"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        mvc.perform(get("/api/customers?page=abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        mvc.perform(get("/api/customers?memberLevel=PLATINUM"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }
}
