# 문서 인덱스

이 폴더는 프로젝트의 최소 문서 체계를 유지하기 위한 기준 문서만 보관합니다.

## 우선순위

1. [.github/copilot-instructions.md](../../.github/copilot-instructions.md)
2. [core/system-architecture.md](core/system-architecture.md)
3. [official/official-domain-guide.md](official/official-domain-guide.md)

## 기능 문서

- [core/table-naming-standard.md](core/table-naming-standard.md): 재사용 가능한 업무코드와 테이블 명명·관계·데이터 사전 기준
- [core/column-standard.md](core/column-standard.md): 표준 컬럼, 기관·사업장 범위와 감사 컬럼 기준
- [core/tenant-data-policy.md](core/tenant-data-policy.md): 기관·사업장 권한, FK 적용 범위, 데이터 분리, 변경 이력과 격리 검증 기준
- [core/tenant-ddl-inventory.md](core/tenant-ddl-inventory.md): 기관·사업장 전환을 위한 현재 DDL 전수 조사와 미완료 범위
- [core/operating-table-status.md](core/operating-table-status.md): 운영 테이블 목록 기준 유지·명명 변경 후보·추가 DDL 현황
- [core/workspace-layout.md](core/workspace-layout.md): ERP·마이페이지·커뮤니티·시스템 작업공간의 적용 경계, 탭 상태, 브라우저 저장 정책과 재사용 방법
- [core/grid-excel.md](core/grid-excel.md): 공통 그리드 엑셀 함수, 다중 시트, 서버 검증과 운영 제한
- [core/personnel-assignment.md](core/personnel-assignment.md): 본무·겸임 발령 반영 규칙과 DB 스케줄 운영

## DB 마이그레이션

- [조직개편 스냅샷 전환](../table/hrm_department_migration.sql): 기존 `hrm_org_dept`의 전역 부서코드 유일성을 조직개편 단위로 변경

## 읽는 원칙

- 문서는 중복을 줄이고, 필요한 규칙만 유지합니다.
- 하네스 문서는 일반 작업 문서에서 제외합니다.
- 현재는 `official` 구조를 기준으로 정립하고, 이후 다른 대분류는 이 패턴을 확장합니다.
- 작업이 끝난 문서는 삭제하거나 정리합니다.
