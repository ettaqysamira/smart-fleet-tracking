# Smart Fleet design QA

## Source visual truth

- Primary reference: `C:/Users/ASUS/Downloads/ChatGPT Image Dec 8, 2026, 03_32_24 AM.webp`
- Supporting references: `C:/Users/ASUS/Downloads/ChatGPT Image Dec 8, 2026, 03_31_56 AM.webp`, `C:/Users/ASUS/Downloads/ChatGPT Image Dec 8, 2026, 03_32_10 AM.webp`, `C:/Users/ASUS/Downloads/ChatGPT Image Dec 8, 2026, 03_32_31 AM.webp`
- Intended state: desktop fleet command center with task rail, map, vehicle detail, KPI cards and route/alert context.

## Implementation evidence

- URL: `http://127.0.0.1:4173/`
- Browser-rendered capture: Codex Desktop Chrome/CUA capture at 1536 × 820 px, with the browser chrome visible and a responsive desktop viewport.
- A second narrow capture was inspected at 747 × 820 px to verify the responsive sidebar/menu treatment.
- Density normalization: no raster resizing applied; screenshots were inspected at the browser-reported display scale.
- Primary interactions tested: opening and closing the “Créer une mission” modal, selecting a truck marker, filtering “À risque”, returning to “Tous”, opening the responsive menu, and confirming the accessibility tree exposes the dashboard controls.

## Comparison evidence

- Full view: the implementation preserves the reference hierarchy — dark persistent navigation, pale workspace, orange attention accent, left priority queue, large central map, right selected-truck panel, and performance indicators.
- Focused map region: OpenStreetMap tiles, vehicle markers, traffic incident card, map controls and legend are visible and selectable.
- Focused detail region: selected truck, driver, route summary, progression, operating metrics, alert and recent activity remain readable in the desktop layout.
- Intentional product adaptation: references use a generic external fleet brand and US examples; the implementation uses Smart Fleet, French copy, Moroccan hubs/routes and local operational labels.

## Findings

- No actionable P0/P1/P2 mismatch found in the inspected states.
- The reference truck render is represented by the existing `lucide-react` truck icon so the app remains self-contained and dependency-safe; this is an intentional product adaptation, not a placeholder control.

## Live tracking verification

- The map uses OpenStreetMap raster tiles with visible attribution.
- Leaflet provides the real map interaction: zoom, pan, recenter, click popups and marker updates from latitude/longitude.
- The frontend connects to the tracking service through WebSocket/STOMP at `/topic/positions/{companyId}` and falls back to the latest-position REST endpoint.
- The header reports `GPS live`, `Connexion GPS` or `GPS hors ligne` truthfully; seed and simulator positions remain explicitly labelled as simulated/reference data.
- A real live-feed screenshot still requires the tracking service, authentication/configuration and a GPS device or simulator to be running.

final result: passed
