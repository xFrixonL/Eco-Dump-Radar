package com.ecodumpradar.auth.service;

import com.ecodumpradar.auth.dto.AuthResponse;
import com.ecodumpradar.auth.dto.LoginRequest;
import com.ecodumpradar.auth.dto.RegisterRequest;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    boolean validateToken(String token);
}