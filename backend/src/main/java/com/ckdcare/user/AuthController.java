package com.ckdcare.user;

import com.ckdcare.common.ApiException;
import com.ckdcare.security.AppUserPrincipal;
import com.ckdcare.security.CurrentUser;
import com.ckdcare.user.UserDtos.LoginRequest;
import com.ckdcare.user.UserDtos.MeResponse;
import com.ckdcare.user.UserDtos.SignupRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UserAccountService accounts;
    private final CurrentUser currentUser;

    public AuthController(AuthenticationManager authenticationManager, SecurityContextRepository securityContextRepository,
                          UserAccountService accounts, CurrentUser currentUser) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.accounts = accounts;
        this.currentUser = currentUser;
    }

    /** Called by the SPA on start-up so the XSRF-TOKEN cookie is issued before the first POST. */
    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    MeResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest request, HttpServletResponse response) {
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(req.username().trim(), req.password()));
        } catch (DisabledException e) {
            throw ApiException.forbidden("ACCOUNT_PENDING", "Your access request is waiting for administrator approval");
        } catch (LockedException e) {
            throw ApiException.forbidden("ACCOUNT_LOCKED", "This account has been rejected or disabled. Contact the administrator.");
        } catch (BadCredentialsException e) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Username or password is incorrect");
        }
        request.getSession(true);
        request.changeSessionId(); // session fixation protection
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return toMe((AppUserPrincipal) auth.getPrincipal());
    }

    @GetMapping("/me")
    MeResponse me() {
        return toMe(currentUser.principal());
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, String> signup(@Valid @RequestBody SignupRequest req) {
        accounts.signup(req);
        return Map.of("message", "Request sent. An administrator must approve your account before you can sign in.");
    }

    private static MeResponse toMe(AppUserPrincipal p) {
        return new MeResponse(p.getId(), p.getUsername(), p.getFullName(), p.getRole());
    }
}
