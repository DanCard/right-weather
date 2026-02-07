# Redesign Desktop App to Match Weather Widget

## Goal
Rewrite `desktop/src/desktopMain/kotlin/com/rightweather/desktop/Main.kt` to visually match the weather-widget's dark glass-morphism aesthetic with Canvas-rendered temperature graphs.

## Color Palette (from weather-widget)

| Name | Hex | Usage |
|------|-----|-------|
| Background | `#1C1C1E` | App background |
| Card Surface | `#2A2A2E` | Card backgrounds |
| Card Border | `#3A3A3E` | Card outlines |
| Widget BG | `#80000000` | Semi-transparent overlay |
| Text Primary | `#FFFFFF` | Main text |
| Text Secondary | `#AAAAAA` | Labels, low temps |
| Blue Accent | `#5AC8FA` | Future forecast bars, hourly curve |
| Orange Today | `#FF9F0A` | Today's bar, current time indicator |
| Yellow History | `#FFD60A` | Past day bars, sunny icon tint |
| Green | `#34C759` | Open-Meteo indicator |
| Primary Blue | `#007AFF` | Buttons |

## Layout Structure

```
┌─────────────────────────────────────────────────┐
│  [Current Temp: 63°F  Mostly Sunny]    [NWS ▾]  │  ← Current conditions card
├─────────────────────────────────────────────────┤
│                                                  │
│  ┌─ Daily Forecast Graph (Canvas) ────────────┐ │
│  │  72°    68°    65°    63°    70°    67°     │ │  ← High temps above bars
│  │   |      |      |      |      |      |     │ │  ← Vertical temp bars
│  │  55°    52°    48°    50°    53°    49°     │ │  ← Low temps below bars
│  │  ☀️     🌤     🌧     🌧     ☀️     🌤     │ │  ← Weather condition emoji
│  │  Today  Sun    Mon    Tue    Wed    Thu     │ │  ← Day labels
│  └────────────────────────────────────────────┘ │
│                                                  │
│  ┌─ Hourly Forecast Graph (Canvas) ───────────┐ │
│  │          ╭──╮                               │ │
│  │    ╭───╮╯    ╰──╮       ╭──╮               │ │  ← Catmull-Rom spline curve
│  │  ──╯              ╰───╮╯    ╰──            │ │     with gradient fill
│  │                        ╰                    │ │
│  │  |                                          │ │  ← Orange "NOW" dashed line
│  │  12p  3p  6p  9p  12a  3a  6a  9a  12p    │ │  ← Hour labels
│  └────────────────────────────────────────────┘ │
│                                                  │
│  ┌─ NWS Text Forecast ───────────────────────┐  │
│  │  Today: 63°F — Mostly Sunny               │  │
│  │  Tonight: 50°F — Partly Cloudy            │  │  ← First 4 NWS periods
│  │  Sunday: 62°F — Areas Of Fog              │  │
│  │  Sunday Night: 51°F — Areas Of Fog        │  │
│  └────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────┘
```

## Implementation Plan

### Step 1: Define color constants and theme

Create a `WeatherColors` object in Main.kt with all hex values from the widget palette. Build a custom `darkColorScheme()` using these colors instead of Material defaults.

### Step 2: Weather condition to emoji mapper

Function `conditionToEmoji(condition: String): String` using the same priority matching as `WeatherIconMapper.kt`:
- thunder/storm → ⛈
- snow/flurries/blizzard → ❄
- rain/drizzle/shower → 🌧
- fog/mist/haze → 🌫
- mostly cloudy → ☁
- partly cloudy → ⛅
- cloudy/overcast → ☁
- clear/sunny → ☀ (day) / 🌙 (night)
- wind → 💨
- fallback → ☀

### Step 3: Current Conditions card

Large temperature display (48sp bold) with condition text and emoji. Styled on dark card (`#2A2A2E`) with `#3A3A3E` border, 16dp rounded corners. API source indicator (NWS/Open-Meteo) shown top-right.

### Step 4: Daily Forecast Graph (Canvas composable)

Port `DailyForecastGraphRenderer` logic to Compose `Canvas`:

- **Temperature bars**: Vertical lines from highY to lowY
  - `Y = graphTop + graphHeight * (1 - (temp - minTemp) / tempRange)`
  - Stroke width: 4dp with `StrokeCap.Round`
  - Colors: Orange for today, blue for future
- **High temp labels**: White text above each bar
- **Low temp labels**: Gray text below each bar
- **Weather emojis**: Drawn below low temp
- **Day labels**: Gray text at bottom ("Today", "Sun", "Mon", etc.)
- Card background: `#2A2A2E` with `#3A3A3E` border

Height: ~250dp fixed.

### Step 5: Hourly Forecast Graph (Canvas composable)

Port `HourlyGraphRenderer` Catmull-Rom spline logic to Compose `Canvas`:

- **Catmull-Rom curve**:
  - Tangent[i] = (P[i+1] - P[i-1]) * 0.5 (with clamped ends)
  - Cubic bezier: cp1 = P[i] + tangent[i]/3, cp2 = P[i+1] - tangent[i+1]/3
  - `path.cubicTo(cp1, cp2, P[i+1])`
- **Gradient fill**: `Brush.verticalGradient` from `#445AC8FA` to transparent, fill area under curve
- **Curve stroke**: `#5AC8FA`, 2dp width
- **Current time indicator**: Orange dashed vertical line with "NOW" label
- **Temperature labels**: At high/low/start/end points with collision avoidance
- **Hour labels**: Every 3-4 hours at bottom ("12p", "3p", etc.)

Height: ~200dp fixed. Show next 24 hours from Open-Meteo hourly data.

### Step 6: NWS Text Forecast section

Simple list of NWS forecast periods in dark cards — period name, temperature, short forecast. Compact single-line rows matching the widget's information density.

### Step 7: Top-level layout

- Remove lat/lon text fields and button from main view (move to a collapsible header or settings)
- App background: `#1C1C1E`
- Vertical scroll with sections: Current → Daily Graph → Hourly Graph → NWS Text
- Location input as a small row at the top with compact styling

## Files to Modify

| File | Action |
|------|--------|
| `desktop/src/desktopMain/kotlin/com/rightweather/desktop/Main.kt` | Full rewrite of UI |

## Key Compose Desktop APIs Used

- `Canvas(modifier)` with `DrawScope` for graphs
- `drawLine()` for temperature bars
- `Path` + `cubicTo()` for Catmull-Rom splines
- `drawPath()` with `Brush.verticalGradient` for gradient fill
- `drawText()` via `TextMeasurer` for labels on canvas
- `drawCircle()` for data points
- `PathEffect.dashPathEffect()` for dashed NOW line
- `Border` modifier for card outlines
- Custom `Color()` with hex values

## Verification

1. `./gradlew :desktop:compileKotlinDesktop` — compiles without errors
2. `./gradlew :desktop:run` — launches, fetch weather, verify:
   - Dark background matches widget (#1C1C1E)
   - Daily bars render with correct colors (orange today, blue future)
   - Hourly curve is smooth with gradient fill
   - Current time orange dashed line visible
   - NWS text forecast displays properly
   - Temperature labels readable, no major overlaps
