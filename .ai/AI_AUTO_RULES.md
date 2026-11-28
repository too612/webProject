# AI_AUTO_RULES 호환 안내

이 파일은 이전에 Cline과 Copilot에서 공통 규칙을 연결하던 경로를 보존하기 위한 호환 안내입니다. 저장소 공통 규칙은 루트 [`AGENTS.md`](../AGENTS.md) 한 곳에서 관리합니다.

- 이 파일의 키워드별 자동 변환 템플릿은 더 이상 적용 기준이 아닙니다. 사용자 요청의 명시적인 의도와 범위를 우선합니다.
- 현재 Cline의 표준 workspace 규칙 경로는 `.clinerules/`, `.cline/rules/`, `AGENTS.md` 등입니다. `.ai/AI_AUTO_RULES.md`를 직접 규칙으로 지정해 둔 기존 설정이 있다면 이 파일을 호환 안내로 사용하고 `AGENTS.md`를 따릅니다.
- Copilot의 저장소 지침은 `.github/copilot-instructions.md`, 경로별 지침은 `.github/instructions/*.instructions.md`에서 설정합니다. Copilot이 이 파일을 자동으로 읽는다고 가정하지 않습니다.

도구별 실제 적용 여부는 Cline Rules 패널과 Copilot 응답의 References에서 확인합니다.
