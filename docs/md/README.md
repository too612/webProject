# 문서 인덱스

이 인덱스는 저장소 문서의 목적과 적용 범위를 안내합니다. **저장소 공통 AI 지침의 정본은 루트 [AGENTS.md](../../AGENTS.md)**이며, 도구별 로딩 안내는 [Copilot 저장소 안내](../../.github/copilot-instructions.md)와 [AI_AUTO_RULES 호환 안내](../../.ai/AI_AUTO_RULES.md)를 확인합니다.

## 시작 순서

1. [AGENTS.md](../../AGENTS.md): Cline·Copilot 등 코딩 도구가 공유하는 저장소 규칙, 구조, 테스트 명령
2. [system-architecture.md](core/system-architecture.md): 기술 구성과 주요 경계
3. [official-domain-guide.md](official/official-domain-guide.md): `official/about/pastor` 기준 구현과 확장 절차. 업무 계약은 기준 구현을 그대로 복제하지 않고 해당 도메인에 맞춥니다.

## 기준 및 설계 문서

| 문서 | 목적 |
|---|---|
| [table-naming-standard.md](core/table-naming-standard.md) | 업무코드, 테이블·관계·제약조건 명명과 데이터 사전 |
| [column-standard.md](core/column-standard.md) | 표준 컬럼, 기관·사업장 범위와 감사 컬럼 |
| [tenant-data-policy.md](core/tenant-data-policy.md) | 기관·사업장 데이터 설계·격리 원칙과 전환 관련 기록. 목표 기준과 현재 적용 상태를 구분해서 읽습니다. |

## 구현 및 운영 가이드

| 문서 | 목적 |
|---|---|
| [auth-permissions.md](core/auth-permissions.md) | 사업장별 프로그램 액션·역할·직접 권한·위임 관리 API와 이관/삭제 검토 대상 |
| [PostgreSQL 빈 DB 초기 생성](../table/README.md) | 테이블과 단일 기관 기준 seed의 실행 및 확인 절차 |
| [workspace-layout.md](core/workspace-layout.md) | ERP·마이페이지·커뮤니티·시스템 작업공간의 탭·URL·미저장 폼 계약 |
| [grid-excel.md](core/grid-excel.md) | 그리드 엑셀 다운로드 API, 검증, 운영 제한 |
| [attachment.md](core/attachment.md) | 공통 첨부 서비스·파일 정책·저장 경로 |
| [personnel-assignment.md](core/personnel-assignment.md) | 인사·겸임 발령 반영과 DB 스케줄 운영 절차 |

## 전환 상태와 조사 기록

- [operating-table-status.md](core/operating-table-status.md)는 2026-11-20 기준 운영 테이블과 저장소 DDL을 대조한 **상태 스냅샷**입니다. 이후 변경 여부를 확인한 뒤 사용합니다.
- [tenant-ddl-inventory.md](core/tenant-ddl-inventory.md)는 DDL 전수 조사 및 이전 카탈로그 결과를 보존한 **역사적 조사 기록**입니다. 문서 자체에 최신 DDL 검증 결과가 아니라고 명시되어 있으므로, 현재 스키마나 배포 가능성의 근거로 사용하지 않습니다.
- 조직개편 스냅샷 전환 SQL은 현재 저장소에 없습니다. 삭제된 이관 파일과 기존 조사 범위는 위 DDL 조사 기록에서 확인하되, 운영 적용 절차로 간주하지 않습니다.

## 문서 운영 원칙

- 코드·DB의 실제 동작이 문서와 다르면 구현과 테스트를 확인하고, 의도된 기준인지 결정한 뒤 정본 문서를 갱신합니다.
- 지속적으로 적용할 기준, 현재 상태, 특정 시점의 조사·실행 기록을 구분합니다. 상태성 문서에는 기준일과 “현재 상태 아님” 여부를 표시합니다.
- 이미 완료된 기록은 감사·이관 근거가 될 수 있으므로 일괄 삭제하지 않습니다. 오래된 내용은 시점·상태를 분명히 하거나 별도 보관하고, 인덱스의 현재 기준 문서와 혼동되지 않게 합니다.
- 도구별 prompt/instructions는 실행 절차만 담고 정책·구현 기준을 복제하지 않습니다. 공통 규칙은 `AGENTS.md`, 상세 기술 기준은 이 인덱스의 정본 문서를 참조합니다.
