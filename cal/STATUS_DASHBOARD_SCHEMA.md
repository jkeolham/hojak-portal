# screensaver-dashboard/v1 — 화면보호기 현황 데이터 스키마

`cal/status_dashboard.json` 한 파일만 갱신해 push하면 화면보호기(`cal/index.html`)가 10분마다 재조회해 반영합니다.
`cal/data.enc`(달력)·`cal/agents_status.json`은 이 스키마와 별개이며 수정하지 않습니다.

## 최상위

```json
{
  "schema": "screensaver-dashboard/v1",
  "updated_at": "2026-12-28T08:29:00+09:00",
  "liv_board": { ... },
  "minami_board": { ... },
  "muse_quota": { ... }
}
```

| 키 | 형식 | 설명 |
|---|---|---|
| `schema` | string | `"screensaver-dashboard/v1"` 고정 |
| `updated_at` | ISO 8601 (+09:00) | 이 파일을 만든 시각 |
| `liv_board` | object | 리브 개발현황판 |
| `minami_board` | object | 미나미 검수현황판 + 오늘 발행 미니 요약 |
| `muse_quota` | object | 뮤즈 주간 쿼터(피클 팀원 제외) |

## liv_board

```json
{
  "updated_at": "2026-12-28T05:40:00+09:00",
  "total": 16, "done": 13, "open": 3,
  "items": [
    { "id": 5, "title": "muse-cc 룩앤필·화면모드 입력", "owners": "유진/윤아", "status": "검수 대기", "next_step": "실기기 전송/초안 유지 확인" }
  ]
}
```

- `items`는 **열린 항목만** 최신순으로 (권장 3~4건 이내, 화면에는 최대 4건까지 표시).
- `id`는 번호(number 또는 string). `status`는 짧은 라벨 권장(`검수 대기`, `진행 중`, `요청 중`, `완료`, `ready` 등 —
  `대기/요청/진행`은 주황, `완료/ready/종결/pass`는 초록으로 표시).

## minami_board

```json
{
  "updated_at": "2026-12-28T08:35:00+09:00",
  "pending": 15, "today_completed": 2, "last_hour": 1,
  "queue_note": "thefishing·fixhomenote·gearlog·bomal 검수 대기 0 · 차단·반려 0",
  "items": [
    { "id": "1", "title": "japari 홈랩 모니터링", "status": "반려", "note": "마지막 권유형 문장 교체 대기" }
  ],
  "publish_date": "2026-12-28",
  "today_publish": [
    { "blog": "japari", "today": 0, "goal": "3", "last_date": "12/27", "gap_days": 0, "week_count": 20 }
  ]
}
```

- `items`: 검수 현황 열린 항목(최대 6건 표시). `id`(선택, 예 `"8/9"`), `title`, `status`, `note`.
  - `status` 색상: `반려/차단` → 빨강, `보류` → 회색, `대기/요청/재확인/진행` → 주황,
    `통과/조건부 통과/완료/종결/ready` → 초록, 그 외 → 파랑.
- `queue_note` (선택): 통계 아래 한 줄 메모(예: 4개 블로그 검수 대기 0건).
- `publish_date` (선택): 오늘 발행 기준일 `YYYY-MM-DD` (없으면 `updated_at`의 날짜 사용).
- `today_publish`: 6개 블로그 오늘 발행 미니 요약 (2×3 그리드).
  - `blog`(키), `today`(오늘 발행 수, number), `goal`(하루 목표, 문자열 예 `"3"`·`"1"`),
    `last_date`(최근 발행일 `M/D`), `gap_days`(연속 공백 일수), `week_count`(최근 7일 발행 수).
  - `gap_days >= 3`이면 주황(`3d`), `>= 4`이면 빨강(`4d`) 배지로 강조합니다.
  - 순서는 배열 순서 그대로 렌더링합니다.

## muse_quota

```json
{
  "updated_at": "2026-12-28T08:25:01+09:00",
  "members": [
    {
      "id": "liv", "name": "LIV", "name_ko": "리브",
      "weekly_used_percent": 100,
      "reset_at": "2026-12-28 06:42 KST",
      "pending": 57,
      "updated_at": "2026-12-28 05:27 KST"
    }
  ]
}
```

- `members`는 배열 또는 `{ "liv": {...}, ... }` 객체 모두 허용. 화면은 `Object.entries()`로 동적 렌더링하므로
  뮤즈 멤버가 늘어나면 카드가 자동 추가됩니다(한 줄 자동 분할).
- **피클 팀원은 넣지 않습니다.** 화면에서도 `iu, woni, may, jarvis, jemi, euntab, igong, wangtab, tabtwo,
  hotab, chiltab, asam, hoeun, nomi` id는 방어적으로 제외합니다.
- `weekly_used_percent`: 0~100 정수. `>= 95` 위험(빨강), `>= 85` 주의(주황), `< 85` 정상(초록).
- `reset_at` / `updated_at`: `"YYYY-MM-DD HH:MM KST"` 문자열 또는 ISO 8601.
- `updated_at`이 `reset_at`보다 이전인데 현재 시각이 이미 `reset_at`을 지났으면 화면이 자동으로
  `리셋 전 캡처` 배지를 띄웁니다(리셋 전에 읽은 값이라는 뜻).
- `updated_at`(최상위)은 미러 시각(`mirrored_at`), 각 멤버의 `updated_at`은 쿼터 파일 갱신 시각입니다.

## 원본 `muse-quota-live/v1` 포맷 호환

`status_dashboard.json`(또는 같은 폴더의 `muse-quota-live.json`)이 아래 원본 포맷이어도 그대로 읽습니다.

```json
{
  "schema": "muse-quota-live/v1",
  "mirrored_at": "2026-12-28 08:25:01 KST",
  "quota": { "liv": { "weekly_used_percent": 100, "reset_at": "2026-12-28 06:42 KST", "updated_at": "2026-12-28 05:27 KST" } },
  "tasks": { "by_member": { "liv": { "pending": 57 } } }
}
```

이 경우 `muse_quota`만 원본에서 채우고 `liv_board`/`minami_board`는 내장 시드(또는 같은 파일에 함께 넣은 값)를 씁니다.
