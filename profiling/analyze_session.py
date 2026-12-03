import json
import os
import re
import sys
from pathlib import Path


def parse_gfxinfo(path: Path) -> dict:
    if not path.exists():
        return {"error": "gfxinfo_framestats.txt not found"}
    text = path.read_text(encoding="utf-8", errors="replace")
    metrics = {}
    patterns = {
        "total_frames": r"Total frames rendered:\s*(\d+)",
        "janky_frames": r"Janky frames:\s*(\d+)\s*\(([\d.]+)%\)",
        "janky_legacy": r"Janky frames \(legacy\):\s*(\d+)\s*\(([\d.]+)%\)",
        "p50_ms": r"50th percentile:\s*(\d+)ms",
        "p90_ms": r"90th percentile:\s*(\d+)ms",
        "p95_ms": r"95th percentile:\s*(\d+)ms",
        "p99_ms": r"99th percentile:\s*(\d+)ms",
        "missed_vsync": r"Number Missed Vsync:\s*(\d+)",
        "high_input_latency": r"Number High input latency:\s*(\d+)",
        "slow_ui_thread": r"Number Slow UI thread:\s*(\d+)",
        "slow_bitmap_uploads": r"Number Slow bitmap uploads:\s*(\d+)",
        "slow_issue_draw": r"Number Slow issue draw commands:\s*(\d+)",
        "deadline_missed": r"Number Frame deadline missed:\s*(\d+)",
    }
    for key, pat in patterns.items():
        m = re.search(pat, text)
        if m:
            if key in ("janky_frames", "janky_legacy"):
                metrics[key] = int(m.group(1))
                metrics[f"{key}_pct"] = float(m.group(2))
            else:
                metrics[key] = int(m.group(1))
    return metrics


def parse_meminfo(path: Path) -> dict:
    if not path.exists():
        return {}
    text = path.read_text(encoding="utf-8", errors="replace")
    res = {}
    for key, pat in [
        ("total_pss_kb", r"TOTAL PSS:\s*(\d+)"),
        ("java_heap_kb", r"Java Heap:\s*(\d+)"),
        ("native_heap_kb", r"Native Heap:\s*(\d+)"),
        ("code_kb", r"Code:\s*(\d+)"),
        ("graphics_kb", r"Graphics:\s*(\d+)"),
        ("views", r"Views:\s*(\d+)"),
    ]:
        m = re.search(pat, text)
        if m:
            res[key] = int(m.group(1))
    return res


def parse_logcat(path: Path) -> dict:
    if not path.exists():
        return {}
    text = path.read_text(encoding="utf-8", errors="replace")
    lines = text.splitlines()
    choreographer_skips = []
    displayed = []
    gc_lines = []
    errors = []
    for line in lines:
        if "Choreographer" in line and "Skipped" in line:
            choreographer_skips.append(line.strip())
        elif "ActivityTaskManager" in line and "Displayed com.aistudio.clipvault.kvxrmp" in line:
            displayed.append(line.strip())
        elif "clipvault" in line.lower() and ("GC" in line or "gc" in line.lower()):
            if "waiting for a blocking gc" in line.lower() or "background" in line.lower() or "alloc" in line.lower():
                gc_lines.append(line.strip())
        elif "FATAL EXCEPTION" in line or "ANR in com.aistudio.clipvault" in line or "StrictMode" in line:
            errors.append(line.strip())
    return {
        "total_lines": len(lines),
        "choreographer_skips_count": len(choreographer_skips),
        "choreographer_skips_sample": choreographer_skips[:10],
        "displayed_events": displayed,
        "gc_events_count": len(gc_lines),
        "gc_events_sample": gc_lines[:10],
        "errors_or_strictmode": errors[:20],
    }


def analyze_perfetto(trace_path: Path, pkg: str) -> dict:
    if not trace_path.exists():
        return {"error": "trace.perfetto-trace not found"}
    try:
        from perfetto.trace_processor import TraceProcessor
    except Exception as e:
        return {"error": f"TraceProcessor import failed: {e}"}

    tp = TraceProcessor(trace=str(trace_path))
    out = {}
    try:
        # 1. Process info
        procs = list(tp.query(f"SELECT upid, pid, name FROM process WHERE name LIKE '%{pkg}%'"))
        out["processes"] = [{"upid": r.upid, "pid": r.pid, "name": r.name} for r in procs]

        # 2. FrameTimeline jank summary
        ft_rows = list(tp.query(f"""
            SELECT
                jank_type,
                present_type,
                COUNT(*) AS cnt,
                ROUND(AVG(dur) / 1e6, 2) AS avg_ms,
                ROUND(MAX(dur) / 1e6, 2) AS max_ms
            FROM actual_frame_timeline_slice a
            JOIN process p ON a.upid = p.upid
            WHERE p.name LIKE '%{pkg}%'
            GROUP BY jank_type, present_type
            ORDER BY cnt DESC
        """))
        out["frame_timeline"] = [
            {
                "jank_type": r.jank_type,
                "present_type": r.present_type,
                "count": r.cnt,
                "avg_ms": r.avg_ms,
                "max_ms": r.max_ms,
            }
            for r in ft_rows
        ]

        # 3. Main-thread state breakdown
        ts_rows = list(tp.query(f"""
            SELECT
                ts.state,
                COUNT(*) AS slices,
                ROUND(SUM(ts.dur) / 1e6, 2) AS total_ms,
                ROUND(MAX(ts.dur) / 1e6, 2) AS max_ms
            FROM thread_state ts
            JOIN thread t ON ts.utid = t.utid
            JOIN process p ON t.upid = p.upid
            WHERE p.name LIKE '%{pkg}%' AND t.is_main_thread = 1
            GROUP BY ts.state
            ORDER BY total_ms DESC
        """))
        out["main_thread_states"] = [
            {
                "state": r.state,
                "slices": r.slices,
                "total_ms": r.total_ms,
                "max_ms": r.max_ms,
            }
            for r in ts_rows
        ]

        # 4. Top slow main-thread slices (> 4ms)
        slow_slices = list(tp.query(f"""
            SELECT
                s.name,
                COUNT(*) AS cnt,
                ROUND(SUM(s.dur) / 1e6, 2) AS total_ms,
                ROUND(AVG(s.dur) / 1e6, 2) AS avg_ms,
                ROUND(MAX(s.dur) / 1e6, 2) AS max_ms
            FROM slice s
            JOIN thread_track tt ON s.track_id = tt.id
            JOIN thread t ON tt.utid = t.utid
            JOIN process p ON t.upid = p.upid
            WHERE p.name LIKE '%{pkg}%' AND t.is_main_thread = 1 AND s.dur > 4000000
            GROUP BY s.name
            ORDER BY max_ms DESC
            LIMIT 25
        """))
        out["slow_main_thread_slices"] = [
            {
                "name": r.name,
                "count": r.cnt,
                "total_ms": r.total_ms,
                "avg_ms": r.avg_ms,
                "max_ms": r.max_ms,
            }
            for r in slow_slices
        ]

        # 5. Top CPU-consuming threads in ClipVault
        cpu_threads = list(tp.query(f"""
            SELECT
                t.name,
                t.is_main_thread,
                COUNT(*) AS sched_slices,
                ROUND(SUM(sc.dur) / 1e6, 2) AS cpu_ms
            FROM sched_slice sc
            JOIN thread t ON sc.utid = t.utid
            JOIN process p ON t.upid = p.upid
            WHERE p.name LIKE '%{pkg}%'
            GROUP BY t.utid
            ORDER BY cpu_ms DESC
            LIMIT 15
        """))
        out["top_cpu_threads"] = [
            {
                "name": r.name,
                "is_main_thread": r.is_main_thread,
                "sched_slices": r.sched_slices,
                "cpu_ms": r.cpu_ms,
            }
            for r in cpu_threads
        ]
    finally:
        tp.close()
    return out


def main():
    if len(sys.argv) < 2:
        print("Usage: python analyze_session.py <session_dir>")
        sys.exit(1)
    session_dir = Path(sys.argv[1])
    pkg = "com.aistudio.clipvault.kvxrmp"
    report = {
        "session_dir": str(session_dir),
        "gfxinfo": parse_gfxinfo(session_dir / "gfxinfo_framestats.txt"),
        "meminfo_before": parse_meminfo(session_dir / "meminfo_before.txt"),
        "meminfo_after": parse_meminfo(session_dir / "meminfo_after.txt"),
        "logcat": parse_logcat(session_dir / "logcat.txt"),
        "perfetto": analyze_perfetto(session_dir / "trace.perfetto-trace", pkg),
    }
    out_path = session_dir / "analysis.json"
    out_path.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
