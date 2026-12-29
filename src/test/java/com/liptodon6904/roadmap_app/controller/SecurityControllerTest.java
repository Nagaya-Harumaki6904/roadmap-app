package com.liptodon6904.roadmap_app.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class SecurityControllerTest {
    @Autowired
    private MockMvc mockMvc;

    /** 未認証ユーザーによる管理画面へのアクセス制限 */
    @Test
    void anonymousAdminAccessTest() throws Exception {
        // 新規登録画面へのアクセス
        mockMvc.perform(get("/admin/tasks/new"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
        // 編集画面へのアクセス
        mockMvc.perform(get("/admin/tasks/{id}/edit", 1L))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
    }
    /** 一般ユーザーによる管理画面へのアクセス制限 */
    @Test
    void generalUserAdminAccessTest() throws Exception {
        // 新規登録画面へのアクセス
        mockMvc.perform(get("/admin/tasks/new")
                        .with(user("viewer").roles("USER")))
                .andExpect(status().isForbidden());
        // 編集画面へのアクセス
        mockMvc.perform(get("/admin/tasks/{id}/edit", 1L)
                        .with(user("viewer").roles("USER")))
                .andExpect(status().isForbidden());
    }

}
