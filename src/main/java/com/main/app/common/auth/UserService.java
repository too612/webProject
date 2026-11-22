package com.main.app.common.auth;

import com.main.app.common.auth.dto.UserDto;
import com.main.app.common.auth.dto.TermsPolicyDto;
import com.main.app.common.auth.dto.UserTermsConsentDto;
import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantRequestFilter;
import com.main.app.common.tenant.TenantScope;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserMapper userMapper;
    private final TenantDomainService tenantDomains;

    private final PasswordEncoder passwordEncoder;

    // 평문으로 저장된 과거 비밀번호 로그인 호환 여부 (운영 기본 비활성)
    @Value("${app.security.allow-plaintext-password:false}")
    private boolean allowPlaintextPassword;

    // 로그인 실패 최대 횟수
    private static final int MAX_LOGIN_FAIL_CNT = 5;
    // 계정 잠금 시간 (분)
    private static final int LOCK_TIME_MINUTES = 30;
    private static final int CONSENT_IP_MAX_LENGTH = 64;
    private static final int USER_AGENT_MAX_LENGTH = 500;
    private static final String CURRENT_USER_ATTRIBUTE = UserService.class.getName() + ".currentUser";

    public TenantScope currentScope() {
        return tenantDomains.requireCurrentScope();
    }

    /**
     * 사용자 ID로 사용자 정보 조회
     * 
     * @param userId 사용자 ID
     * @return 사용자 정보
     */
    public UserDto getUserByUserId(String userId) {
        return userMapper.selectUserByUserId(tenantDomains.requireCurrentScope(), userId);
    }

    public UserDto.CurrentUser requireCurrentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object storedUserId = session == null ? null : session.getAttribute("userId");
        if (!(storedUserId instanceof String userId) || userId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        TenantScope scope;
        if (request.getAttribute(TenantRequestFilter.REQUEST_SCOPE) instanceof TenantScope requestScope) {
            scope = requestScope;
        } else {
            scope = tenantDomains.requireRequestScope(request);
            request.setAttribute(TenantRequestFilter.REQUEST_SCOPE, scope);
        }
        if (!scope.equals(session.getAttribute(TenantRequestFilter.SESSION_SCOPE))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "현재 사업장에 접근할 수 없습니다.");
        }
        if (request.getAttribute(CURRENT_USER_ATTRIBUTE) instanceof CurrentUserCache cached
                && cached.scope().equals(scope) && cached.userId().equals(userId)) {
            return cached.user();
        }
        UserDto.CurrentUser user = userMapper.selectCurrentUser(scope, userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "사용자 정보를 찾을 수 없습니다.");
        }
        request.setAttribute(CURRENT_USER_ATTRIBUTE, new CurrentUserCache(scope, userId, user));
        return user;
    }

    private record CurrentUserCache(TenantScope scope, String userId, UserDto.CurrentUser user) {}

    /**
     * 사용자 시퀀스로 사용자 정보 조회
     * 
     * @param userSeq 사용자 시퀀스
     * @return 사용자 정보
     */
    public UserDto getUserBySeq(Long userSeq) {
        return userMapper.selectUserBySeq(tenantDomains.requireCurrentScope(), userSeq);
    }

    /**
     * 이메일로 사용자 정보 조회
     * 
     * @param email 이메일
     * @return 사용자 정보
     */
    public UserDto getUserByEmail(String email) {
        return userMapper.selectUserByEmail(tenantDomains.requireCurrentScope(), email);
    }

    public UserDto getUserByNameAndEmail(String userName, String email) {
        return userMapper.selectUserByNameAndEmail(tenantDomains.requireCurrentScope(), userName, email);
    }

    public UserDto getUserByUserIdAndEmail(String userId, String email) {
        return userMapper.selectUserByUserIdAndEmail(tenantDomains.requireCurrentScope(), userId, email);
    }

    /**
     * 활성 약관 목록 조회
     *
     * @return 약관 타입별 활성 약관 맵
     */
    public Map<String, TermsPolicyDto> getActiveTermsPolicyMap() {
        List<TermsPolicyDto> policies = userMapper.selectActiveTermsPolicies(tenantDomains.requireCurrentScope());
        Map<String, TermsPolicyDto> result = new LinkedHashMap<>();
        for (TermsPolicyDto policy : policies) {
            result.put(policy.getTermsType(), policy);
        }
        return result;
    }

    /**
     * 사용자 ID 중복 체크
     * 
     * @param userId 사용자 ID
     * @return 사용 가능하면 true, 이미 존재하면 false
     */
    public boolean isUserIdAvailable(String userId) {
        int count = userMapper.checkUserIdExists(tenantDomains.requireCurrentScope(), userId);
        log.debug("아이디 중복 확인: 사용자아이디={}, 조회건수={}", userId, count);
        return count == 0;
    }

    /**
     * 이메일 중복 체크
     * 
     * @param email 이메일
     * @return 사용 가능하면 true, 이미 존재하면 false
     */
    public boolean isEmailAvailable(String email) {
        int count = userMapper.checkEmailExists(tenantDomains.requireCurrentScope(), email);
        log.debug("이메일 중복 확인: 이메일={}, 조회건수={}", email, count);
        return count == 0;
    }

    /**
     * 회원 가입
     * 
     * @param user 사용자 정보
     * @return 등록 성공 여부
     */
    @Transactional
    public boolean registerUser(UserDto user, String consentIp, String userAgent) {
        try {
            // 입력값 검증
            if (user.getUserId() == null || user.getUserId().isEmpty()) {
                throw new IllegalArgumentException("사용자 ID가 비어 있습니다.");
            }
            if (user.getPassword() == null || user.getPassword().isEmpty()) {
                throw new IllegalArgumentException("비밀번호가 비어 있습니다.");
            }
            if (user.getEmail() == null || user.getEmail().isEmpty()) {
                throw new IllegalArgumentException("이메일이 비어 있습니다.");
            }

            // 비밀번호 암호화
            String encodedPassword = passwordEncoder.encode(user.getPassword());
            log.debug("비밀번호 인코딩 완료: 인코딩길이={}", encodedPassword.length());
            user.setPassword(encodedPassword);

            // Boolean 값 처리 (null은 false)
            if (user.getAgreeTerms() == null) {
                user.setAgreeTerms(false);
            }
            if (user.getAgreePrivacy() == null) {
                user.setAgreePrivacy(false);
            }
            if (user.getAgreeMarketing() == null) {
                user.setAgreeMarketing(false);
            }

            // Gender 값 처리 (빈 문자열은 null)
            if (user.getGender() != null && user.getGender().trim().isEmpty()) {
                user.setGender(null);
            }

            if (user.getPostalCode() != null && user.getPostalCode().trim().isEmpty()) {
                user.setPostalCode(null);
            }
            if (user.getAddressLine1() != null && user.getAddressLine1().trim().isEmpty()) {
                user.setAddressLine1(null);
            }
            if (user.getAddressLine2() != null && user.getAddressLine2().trim().isEmpty()) {
                user.setAddressLine2(null);
            }

            log.debug("회원가입 입력값 정규화 완료: 약관동의={}, 개인정보동의={}, 마케팅동의={}, 성별={}",
                    user.getAgreeTerms(), user.getAgreePrivacy(), user.getAgreeMarketing(), user.getGender());

            // 사용자 등록
            int result = userMapper.insertUser(tenantDomains.requireCurrentScope(), user);
            log.debug("회원가입 저장 완료: 저장결과={}", result);

            if (result > 0) {
                saveConsentHistory(user, consentIp, userAgent);
            }

            return result > 0;
        } catch (RuntimeException e) {
            log.error("회원가입 처리 중 오류 발생", e);
            throw e;
        }
    }

    @Transactional
    public boolean registerUser(UserDto user) {
        return registerUser(user, null, null);
    }

    private void saveConsentHistory(UserDto user, String consentIp, String userAgent) {
        String normalizedIp = trimToNullAndMax(consentIp, CONSENT_IP_MAX_LENGTH);
        String normalizedUa = trimToNullAndMax(userAgent, USER_AGENT_MAX_LENGTH);

        insertConsent(user, "TERMS", true, Boolean.TRUE.equals(user.getAgreeTerms()), normalizedIp, normalizedUa);
        insertConsent(user, "PRIVACY", true, Boolean.TRUE.equals(user.getAgreePrivacy()), normalizedIp, normalizedUa);
        insertConsent(user, "MARKETING", false, Boolean.TRUE.equals(user.getAgreeMarketing()), normalizedIp, normalizedUa);
    }

    private void insertConsent(UserDto user, String termsType, boolean isRequired, boolean isAgreed,
            String consentIp, String userAgent) {
        TenantScope scope = tenantDomains.requireCurrentScope();
        String termsVersion = userMapper.selectActiveTermsVersion(scope, termsType);
        if (termsVersion == null || termsVersion.isBlank()) {
            throw new IllegalStateException("활성 약관 버전을 찾을 수 없습니다. termsType=" + termsType);
        }

        UserTermsConsentDto consent = new UserTermsConsentDto();
        consent.setUserSeq(user.getUserSeq());
        consent.setTermsType(termsType);
        consent.setTermsVersion(termsVersion);
        consent.setIsRequired(isRequired);
        consent.setIsAgreed(isAgreed);
        consent.setConsentSource("SIGNUP");
        consent.setConsentIp(consentIp);
        consent.setUserAgent(userAgent);

        int inserted = userMapper.insertUserTermsConsent(scope, user.getUserId(), consent);
        if (inserted != 1) {
            throw new IllegalStateException("약관 동의 이력 저장에 실패했습니다. termsType=" + termsType);
        }
    }

    private String trimToNullAndMax(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    /**
     * 로그인
     * 
     * @param userId   사용자 ID
     * @param password 비밀번호(평문)
     * @return 로그인 성공 시 사용자 정보, 실패 시 null
     */
    @Transactional
    public UserDto login(String userId, String password) {
        String normalizedUserId = userId != null ? userId.trim() : null;
        String rawPassword = password != null ? password : "";

        if (normalizedUserId == null || normalizedUserId.isEmpty() || rawPassword.isEmpty()) {
            log.debug("로그인 입력값 누락: userId={}, passwordEmpty={}", normalizedUserId, rawPassword.isEmpty());
            return null;
        }

        TenantScope scope = tenantDomains.requireCurrentScope();
        UserDto user = userMapper.selectUserByUserId(scope, normalizedUserId);
        log.debug("로그인 사용자 조회: userId={}, userFound={}, status={}, storedPasswordPresent={}",
                normalizedUserId, user != null, user != null ? user.getStatus() : null,
                user != null && user.getPassword() != null && !user.getPassword().isBlank());

        if (user == null) {
            return null;
        }

        if (!user.isAccountUsable()) {
            return null;
        }
        if (user.getLockExpireDt() != null) {
            userMapper.resetLoginFailCnt(scope, normalizedUserId);
            user.setLoginFailCnt(0);
            user.setLockExpireDt(null);
        }

        // 비밀번호 확인
        String storedPassword = user.getPassword();
        boolean passwordMatched;

        if (storedPassword == null || storedPassword.isEmpty()) {
            passwordMatched = false;
        } else if (isBcryptHash(storedPassword)) {
            passwordMatched = passwordEncoder.matches(rawPassword, storedPassword);
        } else if (allowPlaintextPassword) {
            // 과거 평문 비밀번호 호환 처리 (개발 환경 한정). 로그인 성공 시 BCrypt 로 자동 승격한다.
            passwordMatched = rawPassword.equals(storedPassword);
            if (passwordMatched) {
                String encodedPassword = passwordEncoder.encode(rawPassword);
                userMapper.updatePassword(scope, normalizedUserId, encodedPassword);
                log.warn("평문 비밀번호 계정이 로그인되어 BCrypt 로 전환했습니다. userId={}", normalizedUserId);
            }
        } else {
            // 운영 환경에서는 평문 비밀번호 로그인을 허용하지 않는다.
            passwordMatched = false;
            log.warn("평문으로 저장된 비밀번호 계정의 로그인을 차단했습니다. userId={} (관리자 재설정 필요)", normalizedUserId);
        }

        log.debug("로그인 비밀번호 비교 결과: userId={}, passwordMatched={}, storedPasswordType={}",
                normalizedUserId, passwordMatched, storedPassword != null && storedPassword.startsWith("$2") ? "bcrypt" : "plainOrOther");

        if (!passwordMatched) {
            // 로그인 실패 횟수 증가
            userMapper.increaseLoginFailCnt(scope, normalizedUserId);

            // 실패 횟수 확인 후 계정 잠금
            Integer failCnt = user.getLoginFailCnt() != null ? user.getLoginFailCnt() : 0;
            if (failCnt + 1 >= MAX_LOGIN_FAIL_CNT) {
                OffsetDateTime lockExpireDt = OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(LOCK_TIME_MINUTES);
                userMapper.lockAccount(scope, normalizedUserId, lockExpireDt);
            }

            return null;
        }

        // 로그인 성공
        userMapper.resetLoginFailCnt(scope, normalizedUserId);
        userMapper.updateLastLoginDt(scope, normalizedUserId);

        // 보안을 위해 비밀번호 제거
        user.setPassword(null);

        return user;
    }

    /**
     * 사용자 정보 수정
     * 
     * @param user 사용자 정보
     * @return 수정 성공 여부
     */
    @Transactional
    public boolean updateUser(UserDto user) {
        try {
            userMapper.updateUser(tenantDomains.requireCurrentScope(), user);
            return true;
        } catch (RuntimeException e) {
            log.error("회원정보 수정 중 오류 발생. userId={}", user.getUserId(), e);
            throw e;
        }
    }

    /**
     * 비밀번호 변경
     * 
     * @param userId          사용자 ID
     * @param currentPassword 현재 비밀번호
     * @param newPassword     새 비밀번호
     * @return 변경 성공 여부
     */
    @Transactional
    public boolean changePassword(String userId, String currentPassword, String newPassword) {
        try {
            String normalizedUserId = userId != null ? userId.trim() : null;
            if (normalizedUserId == null || normalizedUserId.isEmpty()) {
                return false;
            }

            TenantScope scope = tenantDomains.requireCurrentScope();
            UserDto user = userMapper.selectUserByUserId(scope, normalizedUserId);

            if (user == null) {
                return false;
            }

            // 현재 비밀번호 확인
            String storedPassword = user.getPassword();
            boolean currentPasswordMatched;

            if (storedPassword == null || storedPassword.isEmpty()) {
                currentPasswordMatched = false;
            } else if (isBcryptHash(storedPassword)) {
                currentPasswordMatched = passwordEncoder.matches(currentPassword, storedPassword);
            } else if (allowPlaintextPassword) {
                // 평문 비밀번호 호환은 개발 환경에서만 허용한다.
                currentPasswordMatched = currentPassword.equals(storedPassword);
            } else {
                currentPasswordMatched = false;
            }

            if (!currentPasswordMatched) {
                return false;
            }

            // 새 비밀번호 암호화 후 저장
            String encodedPassword = passwordEncoder.encode(newPassword);
            userMapper.updatePassword(scope, normalizedUserId, encodedPassword);

            return true;
        } catch (RuntimeException e) {
            log.error("비밀번호 변경 중 오류 발생. userId={}", userId, e);
            throw e;
        }
    }

    @Transactional
    public boolean resetPassword(String userId, String newPassword) {
        try {
            String normalizedUserId = userId != null ? userId.trim() : null;
            if (normalizedUserId == null || normalizedUserId.isEmpty()) {
                return false;
            }

            TenantScope scope = tenantDomains.requireCurrentScope();
            UserDto user = userMapper.selectUserByUserId(scope, normalizedUserId);
            if (user == null) {
                return false;
            }

            String encodedPassword = passwordEncoder.encode(newPassword);
            userMapper.updatePassword(scope, normalizedUserId, encodedPassword);
            userMapper.resetLoginFailCnt(scope, normalizedUserId);

            return true;
        } catch (RuntimeException e) {
            log.error("비밀번호 재설정 중 오류 발생. userId={}", userId, e);
            throw e;
        }
    }

    private boolean isBcryptHash(String value) {
        return value != null && value.matches("^\\$2[aby]\\$.{56}$");
    }

    /**
     * 계정 상태 변경
     * 
     * @param userId 사용자 ID
     * @param status 상태 (A: 활성, I: 비활성, D: 삭제)
     * @return 변경 성공 여부
     */
    @Transactional
    public boolean updateStatus(String userId, String status) {
        try {
            userMapper.updateStatus(tenantDomains.requireCurrentScope(), userId, status);
            return true;
        } catch (RuntimeException e) {
            log.error("계정 상태 변경 중 오류 발생. userId={}, status={}", userId, status, e);
            throw e;
        }
    }
}
