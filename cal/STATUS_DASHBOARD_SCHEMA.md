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
| `liv_board` | object | 리브 개발현황판 (축약형) |
| `minami_board` | object | 미나미 검수현황판 (내용 비노출 · `B`/`C` 코드 + status) + 오늘 발행 미니 요약 |
| `muse_quota` | object | 뮤즈 주간 쿼터 (11인 고정, 피클 팀원 제외) |

## liv_board — 리브 개발현황판 (초간결)

```json
{
  "updated_at": "2026-12-28T08:40:00+09:00",
  "total": 16, "done": 13, "open": 3,
  "done_ids": [1, 2, 3, 4, 6, 8, 9, 10, 11, 12, 13, 14, 15],
  "items": [
    { "id": 5, "title": "cc 룩앤필", "status": "검수" }
  ]
}
```

- `items`는 **열린 항목만** (화면에는 최대 4건까지 한 줄 컴팩트 행으로 표시).
  - `id`: 번호(number 또는 string).
  - `title`: **2~3단어 초약어만**. 상세 설명·담당자(`owners`)·다음 단계(`next_step`) 필드는 쓰지 않습니다.
  - `status`: 2글자 이내 짧은 배지 권장(`검수`, `확인`, `진행`, `대기`, `완료` 등 —
    `대기/요청/진행/검수/확인`은 주황, `완료/종결/pass`는 초록으로 표시).
- `done_ids` (선택): 완료된 항목의 **번호만** 배열로. 화면 하단에 `DONE #1 #2 … done`처럼
  아주 작은 번호 칩 한 줄로 표시합니다(제목·설명 없음). 없으면 줄을 숨깁니다.

## minami_board — 미나미 검수현황판 (내용 비노출)

```json
{
  "updated_at": "2026-12-28T08:35:00+09:00",
  "pending": 15, "today_completed": 2, "last_hour": 1,
  "done_count": 2,
  "queue_note": "4곳 대기 0",
  "items": [
    { "kind": "B", "id": 1, "status": "warn" },
    { "kind": "B", "id": 2, "status": "on-going" },
    { "kind": "C", "id": 13, "status": "on-going" }
  ],
  "publish_date": "2026-12-28",
  "today_publish": [
    { "blog": "japari", "today": 0, "goal": "3", "last_date": "12/27", "gap_days": 0, "week_count": 20 }
  ]
}
```

- `items`: 검수 항목 요약(화면에는 3열 컴팩트 타일, 최대 12건). **제목·수정 요청 문구·블로그명·주제 텍스트 등
  상세 내용은 절대 넣지 않습니다.** 타일에는 아래 3개 필드만 표시됩니다.
  - `kind`: `"B"`(블로그) 또는 `"C"`(커뮤니티). 화면 표기는 `B #1`, `C #13`.
  - `id`: 항목 번호(number 또는 string). **정본에 있는 번호만 그대로 사용**하며 임의 번호를 만들지 않습니다.
  - `status`: 정확히 **`"done"` / `"on-going"` / `"warn"`** 3종 중 하나.
    - `done` → 초록 배지(`pill-green`), 초록 좌측 바
    - `on-going` → 파랑 배지(`pill-blue`), 파랑 좌측 바
    - `warn` → 빨강 배지(`pill-red`), 빨강 좌측 바
    - 그 밖의 값이 들어오면 `on-going`으로 간주해 표시합니다.
- `done_count` (선택): 오늘 완료된 검수 건수 요약(숫자). 상단 범례 `done {n}` 카운트에 반영됩니다
  (`items` 안 `done` 타일 수와 비교해 큰 값을 사용).
- 상단 범례는 `done / on-going / warn` 3종을 항상 표시합니다: `● done 2  ● on-going 6  ● warn 3`.
- `queue_note` (선택): 통계 아래 한 줄 짧은 메모(예: `4곳 대기 0`). 길게 쓰지 않습니다.
- `publish_date` (선택): 오늘 발행 기준일 `YYYY-MM-DD` (없으면 `updated_at`의 날짜 사용).
- `today_publish`: 6개 블로그 오늘 발행 미니 요약 (3×2 그리드).
  - `blog`(키), `today`(오늘 발행 수, number), `goal`(하루 목표, 문자열 예 `"3"`·`"1"`),
    `last_date`(최근 발행일 `M/D`), `gap_days`(연속 공백 일수), `week_count`(최근 7일 발행 수).
  - `gap_days >= 3`이면 주황(`3d`), `>= 4`이면 빨강(`4d`) 배지로 강조합니다.
  - 순서는 배열 순서 그대로 렌더링합니다.

## muse_quota — 뮤즈 주간 쿼터 (11인 고정 · 6열×2행)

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
- **고정 표시 순서(11인)**: `liv`, `jena`, `minami`, `seolhyun`, `yuri`, `yujin`, `yoona`, `hyori`, `sujeong`,
  `choa`, `taeyeon`. 화면은 이 순서대로 **6열×2행**(첫 행 6명 · 둘째 행 5명) 컴팩트 카드로 배치합니다.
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

이 경우 `muse_quota`만 원본에서 채우고 `liv_board`/`minami_board`는 내장 시드(또는 같은 파일에 함께 넣은 값)를 씁니다.
원본에 없는 7명은 `미수집` 카드로 표시됩니다.
