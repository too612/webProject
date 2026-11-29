package com.main.app.official.about.people.dto;

import com.main.app.common.tenant.TenantScope;
import lombok.Data;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class PeopleDto {
    /** 상세 조회에 사용할 서버 확인 범위와 사번이다. */
    public record DetailQuery(TenantScope scope, String employeeNo) {
        public long ctxTenantId() { return scope.tenantId(); }
        public long ctxBranchId() { return scope.branchId(); }
    }

    private String headline;
    private String summary;
    private PastorProfile pastor;
    private List<LeaderCard> leaders = new ArrayList<>();

    @Data
    public static class PastorProfile {
        private String name;
        private String title;
        private String greeting;
        private String imageUrl;
        private List<Education> educations = new ArrayList<>();
        private List<Career> careers = new ArrayList<>();
    }

    @Data
    public static class LeaderCard {
        private String name;
        private String role;
        private String ministry;
        private String intro;
        private String imageUrl;
        private List<Education> educations = new ArrayList<>();
        private List<Career> careers = new ArrayList<>();
    }

    @Data
    public static class Education {
        private String schoolTypeName;
        private String schoolName;
        private String degreeName;
        private String major;
        private String graduationStatusName;
        private String admissionDate;
        private String graduationDate;
        private boolean finalEducation;
    }

    @Data
    public static class Career {
        private String companyName;
        private String hireDate;
        private String retireDate;
        private String employmentTypeName;
        private String jobTitle;
        private String jobResponsibility;
    }

    /** DB 조회용 인사 행을 화면 프로필과 구분한다. */
    @Data
    public static class MemberRow {
        private String employeeNo;
        private String nameKo;
        private String gradeCode;
        private String gradeName;
        private String positionCode;
        private String positionName;
        private String employmentTypeName;
        private String serviceStatusName;
        private String profilePhotoUrl;
        private String aiSummary;
        private String deptName;
        private String dutyName;
        private LocalDate hireDate;
    }

    /** DB 날짜를 유지하는 학력 행이며 화면 날짜 변환은 Service가 담당한다. */
    @Data
    public static class EducationRow {
        private String schoolTypeName;
        private String schoolName;
        private String degreeName;
        private String major;
        private String graduationStatusName;
        private LocalDate admissionDate;
        private LocalDate graduationDate;
        private boolean finalEducation;
    }

    /** DB 날짜를 유지하는 경력 행이다. */
    @Data
    public static class CareerRow {
        private String companyName;
        private LocalDate hireDate;
        private LocalDate retireDate;
        private String employmentTypeName;
        private String jobTitle;
        private String jobResponsibility;
    }
}