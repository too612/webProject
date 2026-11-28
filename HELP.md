# 프로젝트 도움말

## 문서와 저장소 지침

- 문서 탐색은 [문서 인덱스](docs/md/README.md)에서 시작합니다.
- Cline과 Copilot이 공유하는 저장소 지침은 [AGENTS.md](AGENTS.md)에 있습니다.
- Copilot 전용 안내는 [.github/copilot-instructions.md](.github/copilot-instructions.md)에서 확인합니다.

## 기술 구성

- 백엔드: Java 25, Spring Boot, PostgreSQL, MyBatis
- 프론트엔드: React 18, TypeScript, Vite

## 주요 검증 명령

저장소 루트에서 백엔드를 검증합니다.

```powershell
.\gradlew.bat compileJava
.\gradlew.bat test
```

프론트엔드 빌드와 개발 서버는 `frontend` 폴더에서 실행합니다.

```powershell
Set-Location frontend; npm run build
Set-Location frontend; npm run dev
```

도메인별 테스트 및 데이터베이스 테스트의 안전 조건은 [AGENTS.md](AGENTS.md)와 관련 기능 문서를 먼저 확인합니다. 운영 데이터베이스를 테스트 대상으로 사용하지 않습니다.
