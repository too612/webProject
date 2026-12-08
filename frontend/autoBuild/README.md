# Windows 명령으로 개발과 배포 빌드

저장소 루트의 Windows PowerShell에서 실행한다.

## 로컬 개발 서버

```powershell
.\dev-server-control.ps1 -Action start
.\dev-server-control.ps1 -Action status
.\dev-server-control.ps1 -Action stop
.\dev-server-control.ps1 -Action restart
```

`start`는 백엔드, 백엔드 연속 컴파일, 프론트 콘솔 창을 연다. 콘솔이 열렸다는 메시지가 서버 기동 성공을 뜻하지는 않는다. `status`에서 8080과 5173 포트와 각 콘솔을 확인하고, 기동에 실패했으면 해당 창의 오류를 확인한다. 포트가 이미 사용 중이면 `start`는 실행하지 않는다. 포트 PID는 다른 프로그램일 수도 있으므로 콘솔 PID와 구별한다.

상태 파일의 PID나 같은 이름의 창이라도 프로젝트 경로와 실행 명령이 일치하지 않으면 일반 `stop`에서 종료하지 않는다. 정상 종료되지 않은 프로세스가 있다면 `status`와 해당 콘솔을 확인한다.

`force-kill`은 8080 또는 5173 포트를 점유한 **다른 프로그램도 종료할 수 있다**. 포트 점유 프로세스를 확인하고 종료해도 될 때만 사용한다.

```powershell
.\dev-server-control.ps1 -Action force-kill
```

## 서버 전송용 빌드

변경된 부분에 맞는 명령 하나를 선택한다. `all`은 백엔드와 프론트를 모두 빌드한다.

```powershell
.\frontend\autoBuild\build-deploy.ps1 -Target backend
.\frontend\autoBuild\build-deploy.ps1 -Target frontend
.\frontend\autoBuild\build-deploy.ps1 -Target all
```

백엔드는 `bootJar`를 실행해 `build\libs\app-next.jar`를, 프론트는 `npm.cmd run build` 후 `frontend\dist`를 압축해 `build\libs\frontend-next.tar.gz`를 만든다. 해당 대상의 기존 전송 파일은 성공 시 덮어쓴다. 파일의 SHA-256이 출력되며, 서버 전송 후 비교한다.

`Deployment build completed`가 출력되지 않거나 오류가 발생하면 **기존 전송 파일이 남아 있어도 사용하지 않는다**. `all`에서 모든 빌드와 압축 검증이 끝나기 전에는 전송 파일을 교체하지 않지만, 파일 교체 중 오류가 나면 일부만 교체됐을 수 있다. 빌드와 전송은 별개이며 이 명령은 서버에 접속하거나 배포하지 않는다.

## 실행 정책으로 차단된 경우

직접 실행이 차단되면 다음처럼 실행할 수 있다. `Action` 또는 `Target`은 필요한 값으로 바꾼다. 실행 정책 옵션은 해당 PowerShell 프로세스에만 적용되며 시스템 정책을 변경하지 않는다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\dev-server-control.ps1 -Action status
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\frontend\autoBuild\build-deploy.ps1 -Target all
```

## Ubuntu 서버에서 반영하기

로컬 빌드와 MobaXterm 파일 업로드는 계속 필요하다. `deploy.sh`는 소스를 가져오거나 서버에서 빌드하지 않는다.

### 최초 설치

`churchadmin` SFTP로 이 폴더의 `deploy.sh`, `deploy-site.conf`를 기존 `/home/churchadmin/church-deploy`에 업로드한다. `deploy-site.conf`에는 공개 HTTPS 주소 한 줄만 있으며 비밀번호나 환경 파일을 넣지 않는다.

서버의 `churchadmin` SSH 창에서 실행한다.

```bash
cd /home/churchadmin/church-deploy
bash -n deploy.sh
chmod 700 deploy.sh
chmod 600 deploy-site.conf
./deploy.sh status
```

`bash -n`은 정상일 때 출력이 없다. 파일은 LF 개행으로 전송한다. `status`는 서비스 상태 필드를 출력하며 설정·자격정보·로그 전체를 출력하지 않는다. 실행에는 Bash, sudo, systemctl, flock, curl, GNU tar와 기본 파일 명령이 필요하다. **실제 서버 설치·반영은 아직 검증되지 않았으므로 최초 사용은 단계별로 확인한다.**

### 일상 반영 절차

1. Windows에서 변경 대상에 맞게 빌드한다. 둘 다 변경했다면 `-Target all`을 사용한다. `Deployment build completed`와 각 파일의 SHA-256을 확인한다.
2. 해당 산출물(`app-next.jar`, `frontend-next.tar.gz`)을 SFTP로 서버의 `/home/churchadmin/church-deploy`에 업로드한다.
3. 서버에서 `churchadmin`으로 아래 순서대로 실행한다. 두 대상을 모두 반영할 때의 예시이며, 각 명령이 성공한 뒤 다음 명령을 실행한다.

   ```bash
   cd /home/churchadmin/church-deploy
   ./deploy.sh status
   ./deploy.sh deploy backend
   ./deploy.sh deploy frontend
   ./deploy.sh status
   ```

   백엔드만 변경했다면 `deploy backend`만, 프론트만 변경했다면 `deploy frontend`만 실행한다. 프론트 배포는 실행 중인 백엔드의 API 응답이 정상이어야 한다. 일반 반영에서는 `stop`과 `start`를 별도로 실행하지 않는다.
4. 배포 결과와 백업 경로를 확인하고 브라우저에서 화면·로그인·새로고침·업무 동작 및 연혁 이미지를 확인한다.

#### 배포 전 상태 확인

`status`에서 `ActiveState=active`, `SubState=running`이면 서비스가 실행 중이다. `MainPID`가 0이 아닌 값이고 `Result=success`이면 정상 실행 상태를 판단하는 데 도움이 된다. 다만 이 출력은 프로세스 상태이므로 API와 화면의 정상 동작까지 보장하지 않는다. 비정상 상태라면 원인을 확인한 뒤 반영한다.

#### SHA-256 입력

각 `deploy`는 `Uploaded SHA-256`을 출력하고 `Paste the SHA-256 printed by the local build:`에서 입력을 기다린다. **해당 대상의 로컬 빌드에서 출력된 SHA-256 64자리**를 붙여 넣는다. 업로드 파일과 일치하지 않으면 반영하지 않는다.

빌드 출력을 찾지 못했다면 서버에 올린 파일과 동일한 로컬 파일을 저장소 루트 PowerShell에서 확인한다.

```powershell
# 백엔드 배포 시
(Get-FileHash .\build\libs\app-next.jar -Algorithm SHA256).Hash
# 프론트 배포 시
(Get-FileHash .\build\libs\frontend-next.tar.gz -Algorithm SHA256).Hash
```

로컬 값과 `Uploaded SHA-256`이 다르면 `Ctrl+C`로 취소하고 올바른 빌드 파일을 다시 업로드한다. 두 대상을 반영할 때는 각 파일의 해시를 각각 입력한다.

#### 결과 확인과 수동 기동·중지

- `deploy backend`: 동일 JAR은 중지 없이 응답 확인 후 보관(`BACKEND_UNCHANGED`). 다른 JAR은 백업·백업 지문 확인·준비·중지·교체·시작·HTTPS 확인을 수행한다.
- `deploy frontend`: 백엔드 응답 확인·기존 웹 루트 백업·새 폴더 준비·웹 루트 전환·API 확인을 수행한다. **기존 폴더에 덮어쓰는 수동 방식과 달리 웹 루트 전체를 새 빌드 내용으로 교체한다.** 별도 파일을 웹 루트에 저장하고 있다면 먼저 배포 범위를 검토한다.
- `start`: 한 번만 시작하고 API가 준비될 때까지 제한된 횟수로 확인한다. `BACKEND_START_OK`가 성공 출력이다. 실패 시 자동 재실행하지 않는다.
- `stop`: `inactive`일 때만 `BACKEND_STOP_OK`를 출력한다. 현재 서버의 종료 코드 143 문제로 `failed`가 나오면 오류 종료한다. `deploy backend`도 교체 전에 중단하며 기존 JAR은 유지된다. 상태를 확인하고 필요한 경우 `start`로 기존 서비스를 복구한다. 실패 상태 초기화나 systemd 설정 변경은 자동으로 하지 않는다.

백엔드 시작 직후 API가 아직 준비되지 않아 `curl: (22) ... 502`와 `Waiting for API readiness`가 일시적으로 출력될 수 있다. 이후 `HTTP 200`과 `BACKEND_START_OK`가 나오면 기동 확인에 성공한 것이다. 기다리는 동안의 502만으로 완료를 판단하지 말고 최종 결과를 확인한다. 제한 횟수 안에 준비되지 않으면 오류와 서비스 상태를 확인한다.

변경된 파일의 배포가 완료되면 `DEPLOY_OK: backend` 또는 `DEPLOY_OK: frontend`와 백업 경로가 출력되고 업로드 파일은 해당 백업 폴더로 옮겨진다. `BACKEND_START_OK`는 기동 확인이며 배포 완료 출력과는 별개다. 동일 JAR을 보관만 한 경우에는 `DEPLOY_OK` 대신 `BACKEND_UNCHANGED`가 출력된다. 실패했다면 다음 대상을 배포하지 말고 아래 복구 안내를 확인한다. 연혁의 백엔드 데이터 복사본은 스크립트가 변경하지 않는다.

서비스만 수동으로 중지하거나 시작해야 할 때는 각각 `./deploy.sh stop`, `./deploy.sh start`를 사용한다.

### 복구

복구 대상과 해당 반영에서 출력된 `backup.NAME`을 명시한다. 다음의 폴더명은 예시이며 실제 기록한 이름으로 바꾼다.

```bash
./deploy.sh rollback backend backup.a1B2c3D4
./deploy.sh rollback frontend backup.a1B2c3D4
```

`ROLLBACK_OK`가 성공 출력이다. 복구 전 상태도 새 백업에 보존한다. 같은 JAR을 보관만 한 백업에는 복구용 이전 JAR이 없으며, 수동 절차의 `frontend-before.tar`는 이 스크립트의 `frontend-before.tar.gz`와 다르므로 수동 복구 절차를 사용한다.

프론트는 새 빌드 전용 폴더를 전환하므로 이전 버전에 없던 파일도 현재 웹 루트에서 빠진다. 두 번의 폴더 이동 사이에 짧은 접근 실패가 가능하며 무중단 배포는 아니다. 이전 웹 루트는 `/var/www/.church-before.*/web`에 추가 보존된다. 백업·준비 폴더·이전 웹 루트는 자동 삭제하지 않으며 공간 관리가 필요하다.

오류 시 `DEPLOY_OK`/`ROLLBACK_OK`를 신뢰하지 말고 종료 코드와 오류를 확인한다. 이미 교체됐을 수 있으므로 출력된 백업 경로로 상태를 확인하고 명시적으로 복구한다. DB·환경 파일·업로드 데이터·Nginx 설정·인증서는 복구 대상이 아니다.

### 도메인 전환과 검증

DNS·인증서·기관 Host 매핑·CORS를 준비하고 검증한 후 서버의 `deploy-site.conf` 한 줄을 새 HTTPS origin으로 변경한다. 스크립트 내부를 수정할 필요는 없다. 이 설정만 바꾼다고 도메인이 연결되는 것은 아니다.

격리된 테스트는 로컬 저장소 루트에서 실행한다. 실제 서버나 프로세스는 변경하지 않는다.

```powershell
node --test .\frontend\autoBuild\deploy-script.test.mjs
```

Windows 기본 Bash 경로는 Git for Windows다. 다른 환경은 `BASH_EXE`에 Bash 실행 파일 경로를 지정한다.
