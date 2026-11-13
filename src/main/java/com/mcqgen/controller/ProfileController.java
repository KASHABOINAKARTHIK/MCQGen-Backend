package com.mcqgen.controller;

import com.mcqgen.dto.Dtos.*;
import com.mcqgen.entity.User;
import com.mcqgen.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final ProfileService profile;
    public ProfileController(ProfileService profile) { this.profile = profile; }

    @GetMapping
    public ProfileResponse get(@AuthenticationPrincipal User u) { return profile.get(u.getId()); }

    @PutMapping
    public ProfileResponse update(@AuthenticationPrincipal User u, @Valid @RequestBody UpdateProfileRequest r) { return profile.update(u.getId(), r); }

    @PutMapping("/password")
    public MessageResponse password(@AuthenticationPrincipal User u, @Valid @RequestBody ChangePasswordRequest r) { return profile.changePassword(u.getId(), r); }

    @DeleteMapping
    public MessageResponse delete(@AuthenticationPrincipal User u, @Valid @RequestBody DeleteAccountRequest r) { return profile.delete(u.getId(), r); }
}
