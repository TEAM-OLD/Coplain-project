# 0002. DB 종류와 테이블 구조

- 날짜: 2026-12-27
- 결정한 사람: 박준서
- 상태: 확정 (2026-12-28, BE 승인)

기능명세 v2와 와이어프레임(S01~S21)을 기준으로 정했다. 면접 테이블은 맨 아래 "면접 테이블을 만들기 전에 정할 것"까지 정한 뒤 만든다.

**[제안]** 표시는 명세에 없거나 명세에서도 "(제안)"이던 내용이다. 우선 이 기준으로 만들고, 문제가 있으면 다시 논의한다.

## 무엇을 정했나

### 큰 원칙

- DB는 PostgreSQL을 쓴다.
- 문제는 테이블로 만들지 않는다. `problems/catalog.json`의 문제 번호만 저장한다([0001](0001-problem-data-json.md)).
- 분석 결과(fact)와 점수처럼 형태가 바뀔 수 있는 데이터는 JSONB로 저장한다. 저장하기 전에 서버가 스키마를 검증한다.
- 음성 파일은 DB에 넣지 않고 파일 위치만 저장한다.
- 데이터의 주인은 `submissions.user_id`로 확인한다. 세션, 턴, 평가는 제출을 거쳐 주인을 찾는다.
- 시각은 모두 시간대를 포함해 저장하고(`timestamptz`), "하루"는 한국 시간으로 계산한다.

### 전체 관계

```mermaid
erDiagram
    users ||--o{ social_accounts : "소셜 연결"
    users ||--o{ consents : "동의"
    users ||--o{ daily_interview_usages : "하루 사용 횟수"
    users ||--o{ submissions : "제출"
    submissions ||--|{ submission_files : "파일"
    submissions ||--o| analysis_jobs : "분석"
    submissions ||--o{ interview_sessions : "회차"
    interview_sessions ||--o{ qa_turns : "질문과 답변"
    interview_sessions ||--o| evaluations : "평가"
```

`email_verifications`는 가입 전에 쓰이므로 `users`와 연결하지 않는다.

### 사용자

**users** (User)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| name | varchar | 소셜 계정은 프로필 이름 |
| login_id | varchar, 빈 값 가능, 중복 불가 | 소셜 계정은 비어 있음 |
| password_hash | varchar, 빈 값 가능 | 소셜 계정은 비어 있음 |
| email | varchar, 빈 값 가능 | 서버가 소문자로 바꿔 저장. 소셜 계정은 비어 있을 수 있음 |
| email_verified | boolean | |
| time_limit_enabled | boolean | 문제풀이 제한시간 사용 여부. 기본값은 사용 **[제안]** |
| default_language | varchar, 빈 값 가능 | `python` / `java` / `cpp` / `javascript` |
| created_at | timestamptz | |
| deleted_at | timestamptz, 빈 값 가능 | 탈퇴를 요청한 시각. 탈퇴하지 않았으면 비어 있음 |

- 일반 계정과 소셜 계정은 별도 계정이다. 그래서 이메일 중복 금지는 **일반 계정끼리만** 적용한다.
- 아이디와 비밀번호는 둘 다 있거나 둘 다 없어야 한다. 일반 계정은 이메일이 반드시 있어야 한다.

**social_accounts** (SocialAccount)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| user_id | bigint, FK | |
| provider | varchar | 구글, 카카오, 네이버 |
| provider_user_id | varchar | 제공자가 준 사용자 ID. `provider`와 묶어 중복 불가 |

**email_verifications** (EmailVerification)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| email | varchar, 중복 불가 | 재발송하면 같은 행을 새 코드로 바꿈 |
| code_hash | varchar | 6자리 코드의 해시 |
| sent_at | timestamptz | 재발송 1분 간격 확인용 |
| sent_count | int | `sent_at`과 같은 날(한국 시간)에 보낸 횟수. 날짜가 바뀌면 1부터 다시 셈 |
| expires_at | timestamptz | 발송 10분 뒤 |
| attempt_count | int | 틀린 횟수. 새 코드를 보내면 0으로 되돌림 |
| verified_at | timestamptz, 빈 값 가능 | 인증을 마친 시각 |

- 코드 하나에 5번까지 틀릴 수 있다. 넘으면 새 코드를 받아야 한다.
- 코드는 이메일마다 하루 10번까지 보낸다.
- 재발송은 새 코드 발송에 성공했을 때만 이전 코드를 바꾼다. 발송에 실패하면 이전 코드와 만료 시각을 그대로 둔다.
- 인증을 마치면 5분 안에 같은 브라우저에서 가입해야 한다. 가입에 실패해도 그 안에는 다시 시도할 수 있다. 어느 브라우저에서 인증했는지는 서버 세션에 둔다.
- 이메일 중복은 중복 확인 버튼을 누를 때와 가입 직전에 확인한다.

**consents** (Consent)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| user_id | bigint, FK | |
| consent_type | varchar | 동의 항목 |
| terms_version | varchar | 약관 버전 |
| agreed_at | timestamptz | |

**daily_interview_usages** **[제안]**

| 컬럼 | 형식 | 설명 |
|---|---|---|
| user_id | bigint, FK | `usage_date`와 묶어 PK |
| usage_date | date | 한국 시간 기준 날짜 |
| used_count | int | 그날 사용한 면접 횟수. 끊긴 면접을 다시 시작한 것은 세지 않음 |

- 면접을 시작할 때 세션 생성과 횟수 증가를 한 트랜잭션에서 처리한다. 하루 한도(3회)는 DB가 아니라 서버 설정값으로 둔다.
- 세션 수를 세지 않고 따로 기록하므로, 세션을 삭제하거나 면접에서 이탈해도 횟수가 되살아나지 않는다.
- 하루 3회를 다 쓴 날에는 문제풀이도 시작할 수 없다. 화면에서 막고, 서버도 풀이를 시작할 때 확인한다.

### 제출과 분석

**submissions** (Submission)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| user_id | bigint, FK | 데이터의 주인 |
| problem_id | bigint | `catalog.json`의 문제 번호. 있는 번호인지 서버가 확인 |
| time_limit_seconds | int, 빈 값 가능 | 풀이 당시 적용한 제한시간. 제한시간을 끄고 풀었으면 비어 있음 |
| started_at | timestamptz | 풀이 시작 시각(서버 기준) |
| submitted_at | timestamptz | 제출 시각(서버 기준) |

- 제출하기 전에는 DB에 아무것도 저장하지 않는다. 풀이 시작 시각은 로그인 세션에 문제별로 두었다가 제출할 때 옮긴다. 로그인 세션은 제한시간보다 길게 유지한다.
- 제한시간은 Basic 30분, Standard 60분이다. 시간이 지나면 작성 중인 코드로 자동 제출한다.
- 제출 뒤에는 수정하지 않는다.

**submission_files** (SubmissionFile)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| submission_id | bigint, FK | |
| path | varchar | 제출 안의 상대경로. 한 제출 안에서 중복 불가 |
| language | varchar, 빈 값 가능 | 지원하는 4개 언어가 아닌 파일은 비어 있음 |
| content | text | 파일 내용 |

- 알고리즘형은 파일 1개, 과제형은 여러 개다. 과제형은 한 제출에 여러 언어를 섞을 수 있다.
- 지원하는 4개 언어가 아닌 파일은 보관만 하고 분석하지 않는다.
- 알고리즘형 파일은 100KB까지 받는다. 크기 제한은 DB가 아니라 서버 설정값으로 둔다. 과제형의 파일 수와 전체 크기는 과제형을 시작하기 전에 정한다.
- 코드 위치(CodeReference)의 `file`은 `path`와 같은 값이다.

**analysis_jobs** (AnalysisJob)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| submission_id | bigint, FK, 중복 불가 | 제출 하나에 분석 하나. 다시 면접을 볼 때 재사용 |
| status | varchar | pending / done / failed |
| attempt_no | int | 몇 번째 시도인지. 첫 분석이 1이고, 재시도하면 같은 행을 pending으로 되돌리고 1 늘림 |
| failure_reason | varchar, 빈 값 가능 | 실패 화면(S19)에 보여 줄 원인 |
| facts | jsonb, 빈 값 가능 | fact 목록 |
| started_at | timestamptz | 제한시간(알고리즘형 2분, 과제형 5분) 판정용 |
| finished_at | timestamptz, 빈 값 가능 | |

- 분석에 실패하면 3번까지 재시도할 수 있다(첫 분석까지 최대 4번). 한도는 DB가 아니라 서버 설정값으로 둔다.
- 결과를 저장할 때 `attempt_no`가 그대로인지 확인한다. 늦게 끝난 이전 시도가 새 결과를 덮어쓰지 않게 하기 위해서다.
- fact마다 종류, 내용, 출처(static / dynamic), 확신도, 코드 위치를 담는다. 정확한 형태는 분석기 실험 뒤에 정한다. 약점 분석에서 같은 약점을 묶어 세려면 "종류"는 자유 문장이 아니라 정해진 값이어야 한다.

### 면접과 평가

**interview_sessions** (InterviewSession)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| submission_id | bigint, FK | |
| round_no | int | 회차. 한 제출 안에서 중복 불가 |
| status | varchar | 진행 중 / 완료 / 중도 종료 / 이탈 |
| progress | varchar, 빈 값 가능 | 질문 재생 / 답변 중 / 변환 중 / 다음 질문 생성. 끝나면 비움 |
| started_at | timestamptz | 면접 날짜로도 사용 |
| ended_at | timestamptz, 빈 값 가능 | |
| deleted_at | timestamptz, 빈 값 가능 | 사용자가 삭제를 요청한 시각. 삭제하지 않았으면 비어 있음 |

**qa_turns** (QATurn)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| session_id | bigint, FK | |
| main_no | int | 몇 번째 메인 질문인지 |
| follow_up_depth | int | 0이면 메인 질문, 1~2면 꼬리질문. `session_id`, `main_no`와 묶어 중복 불가 |
| question_type | varchar | 메인 질문 또는 꼬리질문 유형 |
| concept_tags | jsonb | 개념 태그 목록. 약점 분석용 |
| question_text | text | |
| ref_file, ref_start_line, ref_end_line | varchar, int, int, 모두 빈 값 가능 | 코드 위치. 셋 다 있거나 셋 다 없음 |
| question_ended_at | timestamptz, 빈 값 가능 | 질문 재생이 끝난 시각. 텍스트 면접이면 질문을 화면에 표시한 시각. 답변 제한시간 1분의 기준 |
| answer_started_at | timestamptz, 빈 값 가능 | 답변을 시작한 시각 |
| answered_at | timestamptz, 빈 값 가능 | |
| answer_status | varchar, 빈 값 가능 | 답변함 / 스킵 / 인식 실패. 답변 전에는 비어 있음 |
| answer_text | text, 빈 값 가능 | STT 원본 또는 직접 입력한 텍스트 |
| answer_audio_path | varchar, 빈 값 가능 | 음성 파일 위치. 텍스트 답변이면 비어 있음 |
| scores | jsonb, 빈 값 가능 | 항목별 정수 점수(1~5)와 근거 |
| feedback | text, 빈 값 가능 | 보완 방향 |

- 스킵과 인식 실패를 각각 참/거짓으로 두지 않고 `answer_status` 하나로 합쳤다. 둘 다 참인 잘못된 상태를 막기 위해서다. **[제안]**
- 음성 답변은 질문 재생이 끝난 뒤 1분 안에 시작해야 한다. 녹음 길이의 상한은 두지 않는다.
- 텍스트 답변은 질문이 표시된 뒤 1분 안에 제출해야 한다. 시간이 지나면 쓴 내용이 있을 때는 자동 제출하고, 없으면 스킵으로 처리한다.
- 메인 질문 수와 꼬리질문 깊이의 한도는 DB가 아니라 서버 코드가 지킨다.

**evaluations** (Evaluation)

| 컬럼 | 형식 | 설명 |
|---|---|---|
| id | bigint, PK | |
| session_id | bigint, FK, 중복 불가 | |
| status | varchar | 생성 중 / 완료 / 실패 **[제안]** |
| rubric_version | varchar | 같은 버전끼리만 성장 리포트에서 비교 |
| ratings | jsonb, 빈 값 가능 | 항목별 별점과 근거 |
| overall_rating | numeric(2,1), 빈 값 가능 | 종합 별점. 1.0~5.0, 0.5 단위 |

- 별점은 LLM이 아니라 서버 코드가 `qa_turns.scores`로 계산한다.
- 과제형 루브릭은 항목이 다를 수 있어서 항목을 컬럼으로 고정하지 않는다.
- 성장 리포트와 약점 분석은 저장하지 않고 조회할 때 계산한다.

```json
// qa_turns.scores
[{ "item": "COMPLEXITY", "score": 4, "evidence": "평균 O(n)의 근거를 설명함" }]

// evaluations.ratings
[{ "item": "COMPLEXITY", "rating": 4.0, "evidence": "평균 시간 O(n)의 근거를 밝혔어요." }]
```

### 삭제와 이탈

| 상황 | 처리 |
|---|---|
| 세션 삭제 | 바로 화면에서 숨기고, 1주일 뒤 세션, 턴, 평가, 음성을 삭제한다. 그 제출에 남은 회차가 없으면 제출, 파일, 분석도 삭제한다 |
| 면접 중 이탈 | 상태를 이탈로 바꾸고 세션, 제출, 분석을 모두 남긴다. 사용 횟수는 유지한다 |
| 분석 대기 중 이탈 | 아직 세션이 없으므로 제출을 삭제한다 |
| 중도 종료 | 기록을 남기고 그때까지의 답변으로 평가한다. 점수가 없는 항목은 비워 두고, 성장 리포트에서는 뺀다 |
| 회원 탈퇴 | 바로 로그인을 막고, 1주일 뒤 사용자와 연결된 모든 행과 음성을 삭제한다. 같은 이메일과 아이디는 삭제가 끝난 뒤 다시 쓸 수 있다 **[제안]** |

- 중도 종료하거나 이탈한 세션에 다시 들어가면 멈춘 질문부터 이어서 하지 않고, 같은 제출 코드로 면접을 처음부터 다시 시작한다. 분석 결과는 재사용한다.
- 이렇게 다시 시작할 때는 하루 횟수를 쓰지 않는다. 그날 3회를 다 썼어도 다시 시작할 수 있다.
- 다시 시작한 면접은 새 회차로 저장하고, 이전 회차의 기록은 그대로 둔다. 횟수를 쓰지 않는 것은 그 제출의 가장 최근 회차가 중도 종료나 이탈일 때만이다. 끝까지 마친 뒤 다시 면접을 보면 1회를 쓴다 **[제안]**
- 삭제나 탈퇴를 요청하면 `deleted_at`에 시각을 적는다. 서버가 정기적으로 확인해 1주일이 지난 데이터를 실제로 지운다.
- `deleted_at`이 있는 데이터는 모든 조회와 성장 리포트, 약점 분석에서 뺀다.
- 1주일 안에 되돌리는 기능은 첫 버전에 넣지 않는다 **[제안]**
- 부모 행을 지우면 자식 행도 함께 지워지게 한다(`ON DELETE CASCADE`). 남은 회차에는 삭제를 기다리는 회차도 포함한다. 남은 회차가 있는지는 DB가 알아서 판단하지 못하므로 서버 코드가 확인한다.
- 음성 파일은 DB가 지워 주지 않는다. 파일 삭제가 실패했을 때 다시 시도하는 방법이 필요하다.

### 테이블을 만드는 순서

외래키가 가리키는 테이블이 먼저 있어야 하므로 아래 순서로 나눠 만든다.

1. 가입: `users`, `email_verifications`, `consents`
2. 제출: `submissions`, `submission_files`
3. 분석: `analysis_jobs`
4. 면접과 평가: `interview_sessions`, `qa_turns`, `daily_interview_usages`, `evaluations`
5. 소셜 로그인: `social_accounts`

### 새로 제안하는 코드 값

`COWORK_RULE.md` 3장에 옮긴다(별도 PR). API에서도 같은 값을 쓴다.

| 항목 | 코드 값 |
|---|---|
| 분석 상태 | `PENDING` / `DONE` / `FAILED` |
| 평가 상태 | `PENDING` / `DONE` / `FAILED` |
| 면접 세션 상태 | 진행 중 `IN_PROGRESS` / 완료 `COMPLETED` / 중도 종료 `ENDED_EARLY` / 이탈 `ABANDONED` |
| 면접 진행 | 질문 재생 `QUESTION_PLAYING` / 답변 중 `ANSWERING` / 변환 중 `TRANSCRIBING` / 다음 질문 생성 `GENERATING_QUESTION` |
| 답변 상태 | 답변함 `ANSWERED` / 스킵 `SKIPPED` / 인식 실패 `RECOGNITION_FAILED` |
| 메인 질문 유형 | ① `OVERVIEW` ② `EDGE_CASE` ③ `DESIGN_CHOICE` (과제형은 미정) |
| 꼬리질문 유형 | 불일치 `MISMATCH` / 누락 `OMISSION` / 근거 요구 `EVIDENCE` / 확장 `EXTENSION` |
| 루브릭 항목 | 풀이 설명 `EXPLANATION` / 복잡도 분석 `COMPLEXITY` / 예외·경계 처리 `EDGE_CASE` / 설계 선택 근거 `DESIGN_CHOICE` / 코드 일치도 `CODE_CONSISTENCY` / 꼬리질문 대응 `FOLLOW_UP` |
| 소셜 제공자 | `GOOGLE` / `KAKAO` / `NAVER` |

## 어떤 대안이 있었나

- **MySQL:** 기능은 충분하고 BE가 더 익숙할 수 있다. 명세는 JSONB를 쓸 수 있는 PostgreSQL을 권장한다.
- **fact와 점수를 별도 테이블로 저장:** DB에서 바로 집계하기 쉽다. 대신 분석기와 루브릭이 바뀔 때마다 마이그레이션이 필요하다.
- **세션 수로 하루 횟수 계산:** 테이블이 하나 줄어든다. 대신 세션을 지우면 횟수가 되살아난다.
- **풀이 시작을 DB에 저장:** 서버를 재시작해도 시작 시각이 남는다. 대신 제출하지 않은 풀이를 정리하는 작업이 필요하다.

## 왜 이것을 골랐나

- 분석기와 루브릭은 아직 실험 전이라 형태가 바뀔 가능성이 크다. JSONB로 두면 테이블을 고치지 않고 바꿀 수 있다.
- 한 사용자의 면접은 하루 3회와 끊긴 면접의 재시작 정도라 데이터가 적다. 성장 리포트를 조회할 때 계산해도 부담이 작다.
- 단점: JSONB 안의 값은 DB가 검사해 주지 못한다. 서버의 스키마 검증이 빠지면 잘못된 데이터가 저장된다.

## 면접 테이블을 만들기 전에 정할 것

가입과 제출 테이블은 아래 질문과 관계없이 먼저 만들 수 있다.

| 질문 | 지금 기준 | 확인할 사람 |
|---|---|---|
| 인식 실패한 답변을 채점하는가 | 채점에서 제외 | 전체 |
| 1분 안에 음성 답변을 시작하지 않으면 어떤 상태인가 | 스킵 | 전체 |

이번 결정에서 뺀 것: LLM·TTS·STT 호출 비용 기록, 코가원

문제 데이터에 필요한 추가 항목(BE): 개념 태그, 출처, 입출력 예 설명
