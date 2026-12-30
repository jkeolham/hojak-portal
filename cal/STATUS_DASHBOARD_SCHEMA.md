# screensaver-dashboard/v1 — 화면보호기 현황 데이터 스키마

`cal/status_dashboard.json` 한 파일만 갱신해 push하면 화면보호기(`cal/index.html`)가 10분마다 재조회해 반영합니다.
`cal/data.enc`(달력)·`cal/agents_status.json`은 이 스키마와 별개이며 수정하지 않습니다.

## 최상위

```json
{
  "schema": "screensaver-dashboard/v1",
  "updated_at": "2026-12-28T09:00:00+09:00",
  "liv_board": { ... },
  "minami_board": { ... },
  "muse_quota": { ... }
}
```

| 키 | 형식 | 설명 |
|---|---|---|
| `schema` | string | `"screensaver-dashboard/v1"` 고정 |
| `updated_at` | ISO 8601 (+09:00) | 이 파일을 만든 시각 |
| `liv_board` | object | 리브 개발현황판 숫자 요약 + 전일 발행 미니 요약 |
| `minami_board` | object | 미나미 검수현황판 숫자 요약 + 오늘 발행 미니 요약 |
| `muse_quota` | object | 뮤즈 주간 쿼터 (12인 고정, 피클 팀원 제외) |

## liv_board — 리브 개발현황판 숫자 요약

```json
{
  "updated_at": "2026-12-28T15:09:33+09:00",
  "total": 24, "done": 21, "open": 3, "overdue": 2,
  "yesterday_date": "2026-12-27",
  "yesterday_publish": [
    { "blog": "japari", "yesterday": 2, "goal": "3", "last_date": "12/27", "gap_days": 0, "week_count": 20 }
  ]
}
```

- 공개 화면에는 `total` / `done` / `open` / `overdue` 숫자만 표시합니다.
- 항목 목록, 제목, 담당, 기한, 완료 번호 목록은 공개 JSON에 넣지 않습니다.
- `open > 0`이면 목록이 없어도 `열린 항목 N건`으로 표시하고, `open = 0`일 때만
  `열린 항목 없음`으로 표시합니다. 데이터가 없으면 미수집으로 표시합니다.
- `yesterday_date` (선택, 37번): 전일 발행 기준일 `YYYY-MM-DD` (KST 어제).
- `yesterday_publish` (선택, 37번): DEV·LIV 패널 하단 `YESTERDAY PUBLISH`
  6개 블로그 전일 발행 미니 요약 (3×2 그리드). `today_publish`와 같은 형태에서
  건수 필드만 `yesterday`입니다.
  - `blog`(키), `yesterday`(전일 발행 수, number 또는 `null`=미수집),
    `goal`(하루 목표, 문자열), `last_date`(전일 기준 최근 발행일 `M/D`),
    `gap_days`(전일 기준 연속 공백 일수), `week_count`(전일로 끝나는 최근 7일 발행 수).
  - `gap_days >= 3`이면 주황(`3d`), `>= 4`이면 빨강(`4d`) 배지로 강조합니다.
  - 순서는 배열 순서 그대로 렌더링합니다. 필드가 없으면 `No publish data`로
    표시하고 오래된 값을 실데이터처럼 보여주지 않습니다.
  - 생성은 cal-sync가 6개 블로그 Tistory RSS를 집계합니다 (원문 제목 제외,
    블로그 키와 숫자만). RSS 제공 범위 밖의 과거 글은 셀 수 없어 발행량이
    많은 블로그는 전일 건수가 과소 집계될 수 있습니다.
  - 블로그 1곳 RSS 실패 시 같은 `yesterday_date`의 기존 항목을 보존하고,
    기존 항목도 없으면 숫자 필드를 `null`로 둡니다. 전체 sync는 실패하지 않습니다.

## minami_board — 미나미 검수현황판 숫자 요약

```json
{
  "updated_at": "2026-12-28T15:09:33+09:00",
  "total": 18, "done": 8, "open": 10, "overdue": 5,
  "kind_b": 11, "kind_c": 5, "kind_missing": 2,
  "publish_date": "2026-12-28",
  "today_publish": [
    { "blog": "japari", "today": 0, "goal": "3", "last_date": "12/27", "gap_days": 0, "week_count": 20 }
  ]
}
```

- 공개 화면에는 `total` / `done` / `open` / `overdue`와 kind 건수만 표시합니다.
- `kind_b` / `kind_c`: 생산자 스냅샷에 B/C kind가 적재된 검수 항목 수입니다.
- `kind_missing`: kind가 적재되지 않은 검수 항목 수입니다. 소비자는 없는 kind를
  B 또는 C로 임의 생성하지 않고 `kind 미적재 N건`으로 표시합니다.
  kind 원본 적재는 생산자 몫입니다.
- 항목 목록, 제목, 상태 문구, 대기 메모는 공개 JSON에 넣지 않습니다.
- `publish_date` (선택): 오늘 발행 기준일 `YYYY-MM-DD` (없으면 `updated_at`의 날짜 사용).
- `today_publish`: 6개 블로그 오늘 발행 미니 요약 (3×2 그리드).
  - `blog`(키), `today`(오늘 발행 수, number), `goal`(하루 목표, 문자열 예 `"3"`·`"1"`),
    `last_date`(최근 발행일 `M/D`), `gap_days`(연속 공백 일수), `week_count`(최근 7일 발행 수).
  - `gap_days >= 3`이면 주황(`3d`), `>= 4`이면 빨강(`4d`) 배지로 강조합니다.
  - 순서는 배열 순서 그대로 렌더링합니다.

## seed fallback

화면은 오래된 seed fallback을 실데이터처럼 표시하지 않습니다.
`status_dashboard.json`을 읽지 못하면 보드와 쿼터를 미수집 상태로 표시합니다.
구형 JSON에 항목 목록·제목·완료 번호·대기 메모가 남아 있어도 화면 정규화 단계에서 버립니다.

## muse_quota — 뮤즈 주간 쿼터 (12인 고정 · 6열×2행)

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
    },
    {
      "id": "yuri", "name": "YURI", "name_ko": "유리",
      "weekly_used_percent": null,
      "reset_at": null,
      "pending": null,
      "updated_at": null
    }
  ]
}
```

- `members`는 배열 또는 `{ "liv": {...}, ... }` 객체 모두 허용.
- **고정 표시 순서(12인)**: `liv`, `jena`, `minami`, `seolhyun`, `yuri`, `yujin`, `yoona`, `hyori`, `sujeong`,
  `choa`, `taeyeon`, `karina`. 화면은 이 순서대로 **6열×2행**(첫 행 6명 · 둘째 행 6명) 컴팩트 카드로 배치합니다.
  카리나는 N100 계정이 없어 one-team-imc 전용 이슈 댓글 수집기가 `karina.json`으로 취합합니다(42번).
  JSON에 빠진 멤버는 같은 이름·id로 `미수집` 카드를 자동으로 채우고, 목록에 없는 새 멤버 id는 뒤에 자동 추가됩니다.
- **피클 팀원은 넣지 않습니다.** 화면에서도 `iu, woni, may, jarvis, jemi, euntab, igong, wangtab, tabtwo,
  hotab, chiltab, asam, hoeun, nomi` id는 방어적으로 제외합니다.
- `weekly_used_percent`: 0~100 정수. `null`(또는 빈 값·`read_ok: false`)이면 회색 톤 `—%` · `미수집` 배지 ·
  빈 바로 표시합니다. 추후 크론이 숫자를 채우면 자동으로 `%` · 색상 바 · 상태 배지가 뜹니다.
  - `>= 95` 위험(빨강), `>= 85` 주의(주황), `< 85` 정상(초록).
- `reset_at` / `updated_at`: `"YYYY-MM-DD HH:MM KST"` 문자열 또는 ISO 8601. `null`이면 `—`.
- `updated_at`이 `reset_at`보다 이전인데 현재 시각이 이미 `reset_at`을 지났으면 카드 하단에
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

이 경우 `muse_quota`만 원본에서 채우고 `liv_board`/`minami_board`는 미수집으로 표시합니다.
원본에 없는 멤버는 `미수집` 카드로 표시됩니다.
