package com.example.claudeStorage.repository;

import java.util.Optional;

public class User implements UserRepository {
    @Override
    public Optional<User> findByUserName(String username) {
        if();
    }

    @Override
    public boolean existsByUsername(String username) {
        return false;
    }
}
