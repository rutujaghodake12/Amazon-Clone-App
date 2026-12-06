package com.tka.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tka.entity.AmzUser;
import com.tka.exception.AmzException;
import com.tka.service.AmzService;
import com.tka.util.SessionUtil;

import jakarta.servlet.http.HttpSession;

@Controller
public class AmzController {

    private static final Logger log = LoggerFactory.getLogger(AmzController.class);

    private final AmzService amzService;

    public AmzController(AmzService amzService) {
        this.amzService = amzService;
    }

    @GetMapping("/")
    public String home() {
        return "index";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String password,
            RedirectAttributes redirectAttributes) {

        try {
            AmzUser user = new AmzUser();

            user.setName(name);
            user.setEmail(email);
            user.setPassword(password);

            amzService.registerUser(user);

            redirectAttributes.addFlashAttribute(
                    "success", "Registration successful. Please login.");

            return "redirect:/login";

        } catch (IllegalArgumentException | AmzException e) {

            redirectAttributes.addFlashAttribute("error", e.getMessage());

            return "redirect:/register";
        }
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String loginUser(
            @RequestParam String email,
            @RequestParam String password,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            AmzUser user = amzService.loginUser(email, password);

            session.setAttribute("userId", user.getUserId());
            session.setAttribute("userName", user.getName());
            session.setAttribute("userRole", user.getRole());

            return "ADMIN".equals(user.getRole()) ? "redirect:/admin" : "redirect:/products";

        } catch (AmzException e) {   // InvalidLoginException

            redirectAttributes.addFlashAttribute("error", e.getMessage());

            return "redirect:/login";
        }
    }

    // ------------------------------------------------------------ profile

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        model.addAttribute("user", amzService.getUserById(userId));

        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @RequestParam String name,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String address,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            AmzUser updatedUser = new AmzUser();
            updatedUser.setName(name);
            updatedUser.setPhone(phone);
            updatedUser.setAddress(address);

            AmzUser savedUser = amzService.updateCustomerProfile(userId, updatedUser);

            session.setAttribute("userName", savedUser.getName());

            redirectAttributes.addFlashAttribute(
                    "success", "Profile updated successfully");

        } catch (IllegalArgumentException | AmzException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/profile";
    }

    @PostMapping("/profile/change-password")
    public String changePassword(
            @RequestParam String oldPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        Long userId = SessionUtil.getUserId(session);

        if (userId == null) {
            return "redirect:/login";
        }

        try {
            amzService.changePassword(userId, oldPassword, newPassword, confirmPassword);

            redirectAttributes.addFlashAttribute(
                    "passwordSuccess", "Password changed successfully");

        } catch (IllegalArgumentException | AmzException e) {
            redirectAttributes.addFlashAttribute("passwordError", e.getMessage());
        }

        return "redirect:/profile";
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        log.info("Customer logged out: id={}", session.getAttribute("userId"));
        session.invalidate();
        return "redirect:/login";
    }
}
