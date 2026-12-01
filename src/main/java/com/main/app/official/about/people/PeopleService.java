package com.main.app.official.about.people;

import com.main.app.common.tenant.TenantDomainService;
import com.main.app.common.tenant.TenantScope;
import com.main.app.official.about.people.dto.PeopleDto;
import com.main.app.official.about.people.dto.PeopleDto.CareerRow;
import com.main.app.official.about.people.dto.PeopleDto.DetailQuery;
import com.main.app.official.about.people.dto.PeopleDto.EducationRow;
import com.main.app.official.about.people.dto.PeopleDto.MemberRow;
import com.main.app.official.about.people.dto.PeopleRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PeopleService {

    private final PeopleMapper peopleMapper;
    private final TenantDomainService tenantDomains;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy.MM.dd");

    /** 요청 사업장의 인사와 학력·경력을 화면 응답으로 조합한다. */
    @Transactional(readOnly = true)
    public PeopleDto getPeople() {
        TenantScope scope = tenantDomains.requireCurrentScope();
        List<MemberRow> rows = peopleMapper.selectPeopleMembers(scope);
        rows.removeIf(row -> "원로목사".equals(row.getGradeName()));

        PeopleDto response = new PeopleDto();
        response.setHeadline("섬기는 사람들");
        response.setSummary("다사랑교회를 섬기는 목사님과 장로님, 권사님을 소개합니다.");

        if (rows == null || rows.isEmpty()) {
            PeopleDto.PastorProfile emptyPastor = new PeopleDto.PastorProfile();
            emptyPastor.setName("등록된 구성원이 없습니다.");
            emptyPastor.setTitle("-");
            emptyPastor.setGreeting("표시할 인사 데이터가 없습니다.");
            response.setPastor(emptyPastor);
            response.setLeaders(new ArrayList<>());
            return response;
        }

        int pastorIndex = findMainPastorIndex(rows);
        MemberRow pastorRow = rows.get(pastorIndex);

        PeopleDto.PastorProfile pastor = new PeopleDto.PastorProfile();
        pastor.setName(firstNonBlank(pastorRow.getNameKo(), "이름 미정"));
        pastor.setTitle(resolveRole(pastorRow));
        pastor.setGreeting(firstNonBlank(
                pastorRow.getAiSummary(),
                firstNonBlank(pastorRow.getPositionName(), "섬기는 분") + "으로 함께 섬기고 있습니다."
        ));
        DetailQuery pastorDetails = new DetailQuery(scope, pastorRow.getEmployeeNo());
        pastor.setEducations(mapEducations(pastorDetails));
        pastor.setCareers(mapCareers(pastorDetails));
        pastor.setImageUrl(normalizeImageUrl(pastorRow.getProfilePhotoUrl()));
        response.setPastor(pastor);

        List<PeopleDto.LeaderCard> leaders = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            if (i == pastorIndex) {
                continue;
            }
            MemberRow row = rows.get(i);
            PeopleDto.LeaderCard card = new PeopleDto.LeaderCard();
            card.setName(firstNonBlank(row.getNameKo(), "이름 미정"));
            card.setRole(resolveRole(row));
            card.setMinistry(buildMinistry(row));
            card.setIntro(firstNonBlank(
                    row.getAiSummary(),
                    firstNonBlank(row.getServiceStatusName(), "재직") + " 상태로 섬기고 있습니다."
            ));
            DetailQuery leaderDetails = new DetailQuery(scope, row.getEmployeeNo());
            card.setEducations(mapEducations(leaderDetails));
            card.setCareers(mapCareers(leaderDetails));
            card.setImageUrl(normalizeImageUrl(row.getProfilePhotoUrl()));
            leaders.add(card);
        }
        response.setLeaders(leaders);
        return response;
    }

    /** 기존 생성 경로를 유지한다. Mapper는 아직 실제 저장을 수행하지 않는다. */
    @Transactional
    public void createPeople(PeopleRequest request) throws Exception {
        int result = peopleMapper.insertPeople(request);
        if (result != 1) {
            throw new Exception("섬기는 사람들 정보 등록에 실패했습니다.");
        }
    }

    /** 기존 수정 경로를 유지한다. Mapper는 아직 실제 수정을 수행하지 않는다. */
    @Transactional
    public void updatePeople(Long id, PeopleRequest request) throws Exception {
        int result = peopleMapper.updatePeople(id, request);
        if (result != 1) {
            throw new Exception("섬기는 사람들 정보 수정에 실패했습니다.");
        }
    }

    /** 기존 삭제 경로를 유지한다. Mapper는 아직 실제 삭제를 수행하지 않는다. */
    @Transactional
    public void deletePeople(Long id) throws Exception {
        int result = peopleMapper.deletePeople(id);
        if (result != 1) {
            throw new Exception("섬기는 사람들 정보 삭제에 실패했습니다.");
        }
    }

    private int findMainPastorIndex(List<MemberRow> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (containsPastorTitle(rows.get(i), "담임목사")) {
                return i;
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            if (containsPastorTitle(rows.get(i), "목사")) {
                return i;
            }
        }
        return 0;
    }

    private String resolveRole(MemberRow row) {
        String gradeName = row.getGradeName();
        String positionName = row.getPositionName();
        if (contains(gradeName, "목사")) {
            return gradeName;
        }
        if (contains(positionName, "목사") || contains(positionName, "권사")
                || contains(positionName, "장로")) {
            return positionName;
        }
        if (contains(gradeName, "권사") || contains(gradeName, "장로")) {
            return gradeName;
        }
        return firstNonBlank(gradeName, firstNonBlank(positionName, "직급 미정"));
    }

    private boolean containsPastorTitle(MemberRow row, String title) {
        return contains(row.getGradeName(), title) || contains(row.getPositionName(), title);
    }

    private boolean contains(String value, String text) {
        return value != null && value.contains(text);
    }

    private String buildMinistry(MemberRow row) {
        String positionName = firstNonBlank(row.getPositionName(), "직위 미정");
        String dept = firstNonBlank(row.getDeptName(), "부서 미정");
        return positionName + " / " + dept;
    }

    private List<PeopleDto.Education> mapEducations(DetailQuery query) {
        List<EducationRow> rows = peopleMapper.selectPeopleEducations(query);
        List<PeopleDto.Education> educations = new ArrayList<>();
        for (EducationRow row : rows) {
            PeopleDto.Education education = new PeopleDto.Education();
            education.setSchoolTypeName(firstNonBlank(row.getSchoolTypeName(), "학교"));
            education.setSchoolName(row.getSchoolName());
            education.setDegreeName(row.getDegreeName());
            education.setMajor(row.getMajor());
            education.setGraduationStatusName(row.getGraduationStatusName());
            education.setAdmissionDate(formatDate(row.getAdmissionDate()));
            education.setGraduationDate(formatDate(row.getGraduationDate()));
            education.setFinalEducation(row.isFinalEducation());
            educations.add(education);
        }
        return educations;
    }

    private List<PeopleDto.Career> mapCareers(DetailQuery query) {
        List<CareerRow> rows = peopleMapper.selectPeopleCareers(query);
        List<PeopleDto.Career> careers = new ArrayList<>();
        for (CareerRow row : rows) {
            PeopleDto.Career career = new PeopleDto.Career();
            career.setCompanyName(row.getCompanyName());
            career.setHireDate(formatDate(row.getHireDate()));
            career.setRetireDate(formatDate(row.getRetireDate()));
            career.setEmploymentTypeName(row.getEmploymentTypeName());
            career.setJobTitle(row.getJobTitle());
            career.setJobResponsibility(row.getJobResponsibility());
            careers.add(career);
        }
        return careers;
    }

    private String formatDate(java.time.LocalDate date) {
        return date == null ? null : date.format(DATE_FORMATTER);
    }

    private String firstNonBlank(String value, String defaultValue) {
        return isNotBlank(value) ? value : defaultValue;
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String normalizeImageUrl(String imageUrl) {
        if (!isNotBlank(imageUrl)) {
            return null;
        }
        String trimmed = imageUrl.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("/")) {
            return trimmed;
        }
        return "/" + trimmed;
    }
}