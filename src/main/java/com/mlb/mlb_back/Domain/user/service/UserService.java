package com.mlb.mlb_back.Domain.user.service;

import com.mlb.mlb_back.Domain.user.dto.UpdateProfileRequest;
import com.mlb.mlb_back.Domain.user.dto.UserResponse;
import com.mlb.mlb_back.Domain.user.entity.User;
import com.mlb.mlb_back.Domain.user.repository.UserRepository;
import com.mlb.mlb_back.Global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** 내 정보 조회 */
    public UserResponse getMe(String email) {
        User user = findByEmail(email);
        return UserResponse.from(user);
    }

    /** 닉네임 / 비밀번호 수정 */
    @Transactional
    public UserResponse updateMe(String email, UpdateProfileRequest req) {
        User user = findByEmail(email);

        // 닉네임 변경
        if (req.getNickname() != null && !req.getNickname().isBlank()) {
            if (!req.getNickname().equals(user.getNickname())) {
                if (userRepository.findByNickname(req.getNickname()).isPresent()) {
                    throw new ApiException(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다");
                }
                user.updateNickname(req.getNickname());
            }
        }

        // 비밀번호 변경
        if (req.getNewPassword() != null && !req.getNewPassword().isBlank()) {
            if (req.getCurrentPassword() == null || req.getCurrentPassword().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "현재 비밀번호를 입력해주세요");
            }
            if (!passwordEncoder.matches(req.getCurrentPassword(), user.getPassword())) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "현재 비밀번호가 올바르지 않습니다");
            }
            user.updatePassword(passwordEncoder.encode(req.getNewPassword()));
        }

        return UserResponse.from(user);
    }

    /** 회원 탈퇴 (본인 확인을 위해 현재 비밀번호 검증) */
    @Transactional
    public void deleteMe(String email, String password) {
        User user = findByEmail(email);

        if (password == null || password.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "비밀번호를 입력해주세요");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "비밀번호가 올바르지 않습니다");
        }

        userRepository.delete(user);
    }

    private User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다"));
    }
}