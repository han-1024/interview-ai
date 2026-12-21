package com.han.interview.service;

import com.han.interview.model.dto.LoginRequest;
import com.han.interview.model.dto.RegisterRequest;
import com.han.interview.model.entity.User;
import com.han.interview.model.vo.LoginVO;
import com.han.interview.model.vo.SignSummaryVO;

public interface UserService {

    Long register(RegisterRequest request);

    LoginVO login(LoginRequest request);

    User getCurrentUser(Long userId);

    SignSummaryVO signToday(Long userId);

    SignSummaryVO getSignSummary(Long userId);

    void logout(String token);
}
