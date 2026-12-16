package com.han.interview;

import com.han.interview.util.JwtUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class InterviewAiApplicationTests {

    @Test
    void jwtSignAndVerifyShouldWork() {
        JwtUtils jwtUtils = new JwtUtils("InterviewAiPlatform2027SuperSecretKeyForJwtSigning!", 24);
        String token = jwtUtils.generateToken(1001L, "han_dev");
        Assertions.assertEquals(1001L, jwtUtils.parseUserId(token));
    }

    @Test
    void luaScriptResourceShouldExist() {
        ClassPathResource resource = new ClassPathResource("lua/quota_deduct.lua");
        Assertions.assertTrue(resource.exists(), "Lua 配额原子脚本必须存在于 classpath 下");
    }
}
