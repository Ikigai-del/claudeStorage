package com.example.claudeStorage.service;

import com.example.claudeStorage.dto.request.SignInRequest;
import com.example.claudeStorage.dto.request.SignUpRequest;
import com.example.claudeStorage.dto.response.UserResponse;
import com.example.claudeStorage.exception.InvalidCredentialsException;
import com.example.claudeStorage.exception.UsernameAlreadyExistsException;
import com.example.claudeStorage.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.example.claudeStorage.entity.User;
@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User signUp(SignUpRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameAlreadyExistsException(request.username());
        }

        User user = new User(request.username(), passwordEncoder.encode(request.password()));
        return userRepository.save(user);
    }
    public User authenticate(SignInRequest request){
        return userRepository.findByUsername(request.username())
                .filter(user -> passwordEncoder.matches(request.password(),user.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);
    }

}
