from pathlib import Path
import json
import tempfile
import unittest
import urllib.error
import urllib.request

from tools.real_device_pack.fixtures.server import FixtureServer, endpoint_for_path
from tools.real_device_pack.inventory import (
    JOURNEY_INVENTORY_FILE, load_loading_journeys,
)
from tools.real_device_pack.latency import (
    ClarificationRecord, HardFloorProof, LatencySample, LoadPhaseBreakdown,
    OptimizationTargetRecord, classify_optimization_status,
)
from tools.real_device_pack.tests.test_latency import _sample


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class Fixture046Tests(unittest.TestCase):
    def setUp(self):
        self.server = FixtureServer(port=0)
        self.port = self.server.start()
        self.addCleanup(self.server.stop)

    def request(self, path, headers=None, opener=None):
        req = urllib.request.Request(f"http://127.0.0.1:{self.port}{path}", headers=headers or {})
        handle = opener.open if opener else urllib.request.urlopen
        try:
            with handle(req, timeout=10) as resp:
                return resp.status, resp.read(), dict(resp.headers)
        except urllib.error.HTTPError as exc:
            body = exc.read()
            code = exc.code
            hdrs = dict(exc.headers)
            exc.close()
            return code, body, hdrs

    def test_endpoint_mapping_and_health_lists_new_routes(self):
        self.assertEqual(endpoint_for_path("/dynamic-etag"), "dynamic_etag")
        self.assertEqual(endpoint_for_path("/redirect-chain"), "redirect_chain")
        self.assertEqual(endpoint_for_path("/redirect-chain/final"), "redirect_chain")
        self.assertEqual(endpoint_for_path("/heavy-page"), "heavy_page")
        self.assertEqual(endpoint_for_path("/heavy-page/slow.css"), "heavy_page")
        status, body, _ = self.request("/health")
        self.assertEqual(status, 200)
        data = json.loads(body)
        for endpoint in ("/dynamic-etag", "/redirect-chain", "/heavy-page"):
            self.assertIn(endpoint, data["endpoints"])

    def test_dynamic_etag_revalidation_returns_304_without_body(self):
        status, body, headers = self.request("/dynamic-etag?v=1")
        self.assertEqual(status, 200)
        etag = headers["ETag"]
        self.assertTrue(etag.startswith('"') and etag.endswith('"'))
        self.assertIn(b"Version: 1", body)
        self.assertIn("no-cache", headers.get("Cache-Control", ""))
        status2, body2, headers2 = self.request("/dynamic-etag?v=1", headers={"If-None-Match": etag})
        self.assertEqual(status2, 304)
        self.assertEqual(body2, b"")
        self.assertEqual(headers2["ETag"], etag)
        status3, body3, headers3 = self.request("/dynamic-etag?v=2", headers={"If-None-Match": etag})
        self.assertEqual(status3, 200)
        self.assertIn(b"Version: 2", body3)
        self.assertNotEqual(headers3["ETag"], etag)

    def test_redirect_chain_is_302_then_307_then_final_200(self):
        opener = urllib.request.build_opener(NoRedirect)
        status, _, headers = self.request("/redirect-chain", opener=opener)
        self.assertEqual(status, 302)
        self.assertEqual(headers["Location"], "/redirect-chain?hop=2")
        status, _, headers = self.request("/redirect-chain?hop=2", opener=opener)
        self.assertEqual(status, 307)
        self.assertEqual(headers["Location"], "/redirect-chain/final")
        status, body, _ = self.request("/redirect-chain/final")
        self.assertEqual(status, 200)
        self.assertIn(b"Oops Fixture redirect-chain", body)
        # Default urllib follows the complete chain to the final document.
        status, body, _ = self.request("/redirect-chain")
        self.assertEqual(status, 200)
        self.assertIn(b"Oops Fixture redirect-chain", body)

    def test_heavy_page_primary_html_is_fast_and_secondary_subresources_delay(self):
        status, body, headers = self.request("/heavy-page")
        self.assertEqual(status, 200)
        text = body.decode("utf-8")
        self.assertIn('id="primary-content"', text)
        self.assertIn("/heavy-page/slow.css?ms=350", text)
        self.assertIn("/heavy-page/slow.js?ms=450", text)
        self.assertIn("/heavy-page/slow.svg?ms=550", text)
        self.assertNotIn("https://", text.replace("http://www.w3.org/2000/svg", ""))
        for path, ctype in (
            ("/heavy-page/slow.css?ms=0", "text/css"),
            ("/heavy-page/slow.js?ms=0", "application/javascript"),
            ("/heavy-page/slow.svg?ms=0", "image/svg+xml"),
        ):
            status, payload, hdrs = self.request(path)
            self.assertEqual(status, 200, path)
            self.assertIn(ctype, hdrs["Content-Type"])
            self.assertTrue(payload)

    def test_per_route_and_endpoint_request_counters(self):
        self.request("/page/basic?client=a")
        self.request("/page/second?client=a")
        self.request("/page/basic?client=b")
        counts = self.server.request_counts()
        self.assertEqual(counts.get("/page/basic"), 2)
        self.assertEqual(counts.get("/page/second"), 1)
        self.assertEqual(self.server.count_for_path("/page/basic"), 2)
        self.assertEqual(self.server.count_for_endpoint("page"), 3)
        self.assertEqual(self.server.endpoint_counts().get("page"), 3)
        status, body, _ = self.request("/health")
        self.assertEqual(status, 200)
        health = json.loads(body)
        self.assertEqual(health["request_counts"]["/page/basic"], 2)
        self.assertEqual(health["endpoint_counts"]["page"], 3)

    def test_046_journey_inventory_covers_all_twelve_journeys(self):
        journeys, errors = load_loading_journeys()
        self.assertEqual(errors, [])
        self.assertEqual(len(journeys), 12)
        ids = [j["journey_id"] for j in journeys]
        for expected in (
            "empty_start_search", "typed_url_cold", "link_tap_cross_page",
            "redirect_chain", "back_forward_restore", "repeat_visit_cacheable",
            "explicit_reload", "relaunch_cache_and_reload", "heavy_page_primary_content",
            "rapid_nav_cancel", "private_mode_isolation", "live_smoke_set",
        ):
            self.assertIn(expected, ids)
        private = next(j for j in journeys if j["journey_id"] == "private_mode_isolation")
        self.assertEqual(private["mode"], "private")
        live = next(j for j in journeys if j["journey_id"] == "live_smoke_set")
        self.assertEqual(live["environment"], "live_web")
        self.assertTrue(all(j["repetition_count"] >= 10 for j in journeys))

    def test_046_journey_inventory_rejects_duplicates_and_bad_tiers(self):
        bad = {
            "inventory_version": "1.0.0",
            "journeys": [{
                "journey_id": "dup", "category": "unknown", "environment": "mars",
                "mode": "secret", "repetition_count": 0, "extra": True,
            }, {
                "journey_id": "dup", "category": "initial_load", "environment": "local_fixture",
                "mode": "normal", "repetition_count": 10,
            }],
        }
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / JOURNEY_INVENTORY_FILE
            path.write_text(json.dumps(bad), encoding="utf-8")
            _, errors = load_loading_journeys(path)
        joined = "\n".join(errors)
        self.assertIn("unknown field 'extra'", joined)
        self.assertIn("duplicate journey_id", joined)
        self.assertIn("category", joined)
        self.assertIn("environment", joined)
        self.assertIn("mode", joined)
        self.assertIn("repetition_count", joined)


class Latency046SchemaTests(unittest.TestCase):
    def test_load_phase_breakdown_roundtrip_and_monotonic_validation(self):
        phase = LoadPhaseBreakdown(
            t_action_committed_ms=0, t_nav_initiated_ms=1.5,
            t_first_response_ms=20, t_first_visible_content_ms=35,
            t_interactive_ms=50, t_load_complete_ms=90,
            t_cached_preview_visible_ms=0.5,
        )
        self.assertEqual(phase.validate(), [])
        sample = _sample(load_phase_breakdown=phase)
        self.assertEqual(sample.validate(), [])
        restored = LatencySample.from_dict(sample.to_dict())
        self.assertEqual(restored.load_phase_breakdown.to_dict(), phase.to_dict())
        bad = LoadPhaseBreakdown(
            t_action_committed_ms=0, t_nav_initiated_ms=10,
            t_first_response_ms=5, t_load_complete_ms=20,
            t_cached_preview_visible_ms=25,
        )
        errors = "\n".join(bad.validate())
        self.assertIn("monotonic", errors.lower())
        self.assertIn("cached preview", errors)
        self.assertTrue(any("negative" in e for e in LoadPhaseBreakdown(t_load_complete_ms=-1).validate()))

    def test_optimization_target_record_tiers_and_required_explanations(self):
        def record(speedup, status="target_met_50x_100x_plus", explanation=None, refs=None):
            return OptimizationTargetRecord(
                journey_id="typed_url_cold", metric_name="app_controlled_latency_ms",
                unit="ms", baseline_median=120.0, baseline_p95=140.0,
                after_median=2.0 if isinstance(speedup, (int, float)) else 0.0,
                after_p95=3.0, app_controlled_speedup=speedup,
                end_to_end_baseline_ms=400.0, end_to_end_after_ms=280.0,
                end_to_end_speedup=1.43, external_floor_ms=260.0,
                status=status, evidence_refs=refs if refs is not None else ["artifacts/trace.json"],
                explanation_ref=explanation,
            )

        self.assertEqual(record(60.0).validate(), [])
        self.assertEqual(record("eliminated").validate(), [])
        fallback_missing = record(20.0, "fallback_10x_clarified")
        self.assertTrue(any("explanation_ref" in e for e in fallback_missing.validate()))
        fallback = record(20.0, "fallback_10x_clarified", "floor-explanations.md#j")
        self.assertEqual(fallback.validate(), [])
        below_missing = record(5.0, "failing_unresolved")
        self.assertEqual(below_missing.validate(), [])
        below_approved = record(5.0, "below_10x_exception_approved", "proof.json#j")
        self.assertEqual(below_approved.validate(), [])
        wrong_tier = record(60.0, "fallback_10x_clarified", "x")
        self.assertTrue(any(">=50x" in e for e in wrong_tier.validate()))
        no_refs = record(60.0, refs=[])
        self.assertTrue(any("evidence_refs" in e for e in no_refs.validate()))
        self.assertEqual(classify_optimization_status("eliminated"), "target_met_50x_100x_plus")
        self.assertEqual(classify_optimization_status(50.0), "target_met_50x_100x_plus")
        self.assertEqual(classify_optimization_status(10.0), "fallback_10x_clarified")
        self.assertEqual(classify_optimization_status(9.99), "failing_unresolved")
        self.assertEqual(OptimizationTargetRecord.from_dict(fallback.to_dict()).to_dict(), fallback.to_dict())

    def test_clarification_and_hard_floor_records_validate(self):
        clarification = ClarificationRecord(
            journey_id="typed_url_cold", baseline_value=120.0, after_value=6.0,
            achieved_speedup=20.0, gap_to_50x=30.0,
            external_floor_breakdown=[{"component": "network", "ms": 80}],
            structural_limits_plain_language="Network and engine render floor dominate.",
            reference_comparison="Matches Fenix dispatch path.",
            alternatives_attempted_and_rejected=[{"option": "crawl links", "reason": "privacy/data"}],
            remaining_app_controlled_work=[],
        )
        self.assertEqual(clarification.validate(), [])
        bad_clarification = ClarificationRecord(
            journey_id="", baseline_value=10.0, after_value=1.0, achieved_speedup=60.0,
            gap_to_50x=0.0, external_floor_breakdown=[],
            structural_limits_plain_language="", reference_comparison="",
            alternatives_attempted_and_rejected=[], remaining_app_controlled_work=[],
        )
        self.assertGreaterEqual(len(bad_clarification.validate()), 4)
        proof = HardFloorProof(
            journey_id="typed_url_cold", baseline_value=120.0, after_value=24.0,
            achieved_speedup=5.0, gap_to_50x=96.0,
            external_floor_breakdown=[{"component": "network", "ms": 80}],
            structural_limits_plain_language="Floor dominates.", reference_comparison="ref",
            alternatives_attempted_and_rejected=[{"option": "prefetch", "reason": "bounded"}],
            remaining_app_controlled_work=[], remaining_cost_accounting=[{"ms": 24, "owner": "app"}],
            proof_artifacts=["artifacts/proof.json"], owner_approval_status="pending",
        )
        self.assertEqual(proof.validate(), [])
        proof.owner_approval_status = "approved"
        self.assertTrue(any("approved proof requires" in e for e in proof.validate()))


if __name__ == "__main__":
    unittest.main()
