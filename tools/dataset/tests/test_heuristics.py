import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import heuristics as h
from summary import summarize


class ElevationStatsTest(unittest.TestCase):
    def test_simple_climb(self):
        self.assertEqual(h.elevation_stats([100, 150, 200]), (100, 100, 200))

    def test_noise_is_ignored(self):
        gain, _, _ = h.elevation_stats([100, 101, 100, 102, 101, 100, 102])
        self.assertEqual(gain, 0)

    def test_down_then_up_counts_only_climbs(self):
        gain, low, high = h.elevation_stats([300, 200, 100, 150, 250])
        self.assertEqual((gain, low, high), (150, 100, 300))

    def test_gain_never_negative(self):
        self.assertGreaterEqual(h.elevation_stats([500, 400, 300])[0], 0)

    def test_smooth_keeps_ends(self):
        out = h.smooth([0, 10, 0, 10, 0])
        self.assertEqual((out[0], out[-1]), (0, 0))
        self.assertLess(max(out[1:-1]), 10)


class DifficultyTest(unittest.TestCase):
    def test_bands(self):
        self.assertEqual(h.difficulty(3000, 50), "easy")
        self.assertEqual(h.difficulty(10000, 300), "moderate")
        self.assertEqual(h.difficulty(12000, 1200), "hard")
        self.assertEqual(h.difficulty(25000, 0), "hard")


class TimeTest(unittest.TestCase):
    def test_naismith_with_tranter(self):
        # 10 km flat: 120 min * 1.2 = 144 -> 145
        self.assertEqual(h.estimated_minutes(10_000, 0), 145)
        # 5 km + 500 m up: (60 + 50) * 1.2 = 132 -> 130
        self.assertEqual(h.estimated_minutes(5_000, 500), 130)

    def test_multiple_of_five(self):
        self.assertEqual(h.estimated_minutes(7_321, 213) % 5, 0)


class RouteTypeTest(unittest.TestCase):
    RING = [(0.0, 0.0), (0.0, 0.02), (0.02, 0.02), (0.02, 0.0), (0.0005, 0.0)]
    LINE = [(0.0, 0.0), (0.0, 0.01), (0.0, 0.02), (0.0, 0.03)]
    THERE_AND_BACK = LINE + LINE[-2::-1]

    def test_loop(self):
        self.assertEqual(h.route_type(self.RING, 8000, False), "loop")

    def test_retrace_is_out_and_back(self):
        self.assertEqual(h.route_type(self.THERE_AND_BACK, 6600, False), "out_and_back")

    def test_short_spur_to_feature_is_out_and_back(self):
        self.assertEqual(h.route_type(self.LINE, 3300, True), "out_and_back")

    def test_long_route_to_feature_is_point_to_point(self):
        self.assertEqual(h.route_type(self.LINE, 15000, True), "point_to_point")

    def test_plain_line_is_point_to_point(self):
        self.assertEqual(h.route_type(self.LINE, 3300, False), "point_to_point")


class SummaryTest(unittest.TestCase):
    def test_original_and_factual(self):
        s = summarize("x-1", "Lake District, England", "loop", "hard", 12_340, 812, 978, ["summit", "views"])
        self.assertIn("12.3 km", s)
        self.assertIn("812 m", s)
        self.assertIn("a summit and wide views", s)

    def test_deterministic(self):
        a = summarize("x-1", "R, C", "loop", "easy", 3000, 10, 100, [])
        self.assertEqual(a, summarize("x-1", "R, C", "loop", "easy", 3000, 10, 100, []))


if __name__ == "__main__":
    unittest.main()
