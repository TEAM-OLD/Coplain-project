# Coplain 프론트엔드

Coplain은 코드를 제출하고 그 코드에 대한 구술면접을 연습하는 서비스입니다.
현재 프론트엔드는 React와 JavaScript로 만든 초기 화면까지 구현했습니다.
백엔드를 실행하지 않아도 브라우저에서 `Coplain` 제목을 확인할 수 있습니다.

## 로컬 실행

개발 환경에서 확인한 버전은 Node.js 24.11.0과 npm 11.6.1입니다.
저장소 최상위 폴더에서 다음 명령어를 실행합니다.

```sh
cd frontend
npm ci
npm run dev
```

터미널의 `Local` 주소를 Chrome에서 엽니다. 개발 서버를 종료하려면 터미널에서 `Ctrl+C`를 누릅니다.

## 명령어

모든 명령어는 `frontend/`에서 실행합니다.

| 명령어 | 용도 |
| --- | --- |
| `npm ci` | `package-lock.json`에 기록된 버전으로 의존성을 설치합니다. |
| `npm run dev` | Vite 개발 서버를 실행합니다. |
| `npm run lint` | ESLint로 코드를 검사합니다. |
| `npm run build` | 배포용 파일을 `dist/`에 생성합니다. |
| `npm run preview` | 마지막 빌드 결과를 로컬에서 확인합니다. |

소스를 수정한 뒤 미리보기에 반영하려면 `npm run build`를 다시 실행합니다.

## 화면이 표시되는 과정

1. `index.html`이 화면을 표시할 `root` 요소를 제공하고 `src/main.jsx`를 불러옵니다.
2. `src/main.jsx`가 전역 스타일인 `src/index.css`를 불러오고 `root`에 `App`을 렌더링합니다.
3. `src/App.jsx`가 첫 화면에 표시할 내용을 정의합니다.

## 기능 추가 시 폴더 구성

아래 폴더는 해당 기능을 구현할 때 생성합니다.

| 경로 | 역할 |
| --- | --- |
| `src/pages/` | 문제 목록, 풀이, 면접 등 화면 단위 컴포넌트 |
| `src/components/` | 여러 화면에서 함께 사용하는 UI 컴포넌트 |
| `src/api/` | 서버 요청을 한곳에서 처리하는 API 클라이언트 |
| `src/mocks/` | API 연동 전에 사용할 `docs/api/` 응답 예시 기반 목업 데이터 |

프론트엔드 작업 규칙은 [AGENTS.md](./AGENTS.md)를 참고하세요.
