package com.main.app.common.auth.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Map;

public class UserDto {
    public record CurrentUser(Long userSeq, String userId, String userName, String email, String phone,
            String status, String employeeNo, String gradeCode, String gradeName,
            String positionCode, String positionName) {}

    private Long userSeq; // 사용자 일련번호(PK)
    private String userId; // 사용자 ID (로그인용)
    private String password; // 비밀번호 (암호화 저장)
    private String userName; // 사용자 이름
    private String email; // 이메일
    private String phone; // 전화번호
    private String postalCode; // 우편번호
    private String addressLine1; // 기본 주소
    private String addressLine2; // 상세 주소
    private LocalDate birthDate; // 생년월일
    private String gender; // 성별 (M: 남성, F: 여성)
    private String status; // 계정 상태 (A: 활성, I: 비활성, D: 삭제)
    private String useYn;
    private String erpYn;
    private String communityYn;
    private String mypageYn;
    private String systemYn;
    private Boolean agreeTerms; // 이용약관 동의
    private Boolean agreePrivacy; // 개인정보처리방침 동의
    private Boolean agreeMarketing; // 마케팅 정보 수신 동의
    private LocalDateTime insDt; // 등록일시
    private LocalDateTime uptDt; // 수정일시
    private LocalDateTime lastLoginDt; // 마지막 로그인 일시
    private Integer loginFailCnt; // 로그인 실패 횟수
    private OffsetDateTime lockExpireDt; // 계정 잠금 해제 일시

    public Long getUserSeq() {
        return userSeq;
    }

    public void setUserSeq(Long userSeq) {
        this.userSeq = userSeq;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public String getAddressLine1() {
        return addressLine1;
    }

    public void setAddressLine1(String addressLine1) {
        this.addressLine1 = addressLine1;
    }

    public String getAddressLine2() {
        return addressLine2;
    }

    public void setAddressLine2(String addressLine2) {
        this.addressLine2 = addressLine2;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getUseYn() { return useYn; }
    public void setUseYn(String useYn) { this.useYn = useYn; }
    public String getErpYn() { return erpYn; }
    public void setErpYn(String erpYn) { this.erpYn = erpYn; }
    public String getCommunityYn() { return communityYn; }
    public void setCommunityYn(String communityYn) { this.communityYn = communityYn; }
    public String getMypageYn() { return mypageYn; }
    public void setMypageYn(String mypageYn) { this.mypageYn = mypageYn; }
    public String getSystemYn() { return systemYn; }
    public void setSystemYn(String systemYn) { this.systemYn = systemYn; }

    public boolean isAccountUsable() {
        return "Y".equals(useYn)
                && (lockExpireDt == null || !lockExpireDt.isAfter(OffsetDateTime.now()));
    }

    public Map<String, Boolean> serviceAccess() {
        return Map.of("erp", "Y".equals(erpYn), "community", "Y".equals(communityYn),
                "mypage", "Y".equals(mypageYn), "system", "Y".equals(systemYn));
    }

    public Boolean getAgreeTerms() {
        return agreeTerms;
    }

    public void setAgreeTerms(Boolean agreeTerms) {
        this.agreeTerms = agreeTerms;
    }

    public Boolean getAgreePrivacy() {
        return agreePrivacy;
    }

    public void setAgreePrivacy(Boolean agreePrivacy) {
        this.agreePrivacy = agreePrivacy;
    }

    public Boolean getAgreeMarketing() {
        return agreeMarketing;
    }

    public void setAgreeMarketing(Boolean agreeMarketing) {
        this.agreeMarketing = agreeMarketing;
    }

    public LocalDateTime getInsDt() {
        return insDt;
    }

    public void setInsDt(LocalDateTime insDt) {
        this.insDt = insDt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.insDt = createdAt == null ? null : createdAt.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    public LocalDateTime getUptDt() {
        return uptDt;
    }

    public void setUptDt(LocalDateTime uptDt) {
        this.uptDt = uptDt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.uptDt = updatedAt == null ? null : updatedAt.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    public LocalDateTime getLastLoginDt() {
        return lastLoginDt;
    }

    public void setLastLoginDt(LocalDateTime lastLoginDt) {
        this.lastLoginDt = lastLoginDt;
    }

    public void setLastLoginAt(OffsetDateTime lastLoginAt) {
        this.lastLoginDt = lastLoginAt == null ? null : lastLoginAt.atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    public Integer getLoginFailCnt() {
        return loginFailCnt;
    }

    public void setLoginFailCnt(Integer loginFailCnt) {
        this.loginFailCnt = loginFailCnt;
    }

    public OffsetDateTime getLockExpireDt() {
        return lockExpireDt;
    }

    public void setLockExpireDt(OffsetDateTime lockExpireDt) {
        this.lockExpireDt = lockExpireDt;
    }
}