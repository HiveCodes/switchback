import math
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import geo


class HaversineTest(unittest.TestCase):
    def test_one_degree_of_latitude(self):
        self.assertAlmostEqual(geo.haversine((0, 0), (1, 0)), 111_195, delta=50)

    def test_zero(self):
        self.assertEqual(geo.haversine((10, 20), (10, 20)), 0)


class DouglasPeuckerTest(unittest.TestCase):
    def test_collinear_points_collapse(self):
        line = [(0.0, i * 0.001) for i in range(20)]
        self.assertEqual(geo.douglas_peucker(line, 5), [line[0], line[-1]])

    def test_keeps_corner_beyond_tolerance(self):
        line = [(0.0, 0.0), (0.0, 0.005), (0.005, 0.005)]
        self.assertEqual(geo.douglas_peucker(line, 10), line)

    def test_drops_wiggle_below_tolerance(self):
        wiggle = [(0.0, 0.0), (0.00002, 0.005), (0.0, 0.01)]  # about 2 m off the chord
        self.assertEqual(len(geo.douglas_peucker(wiggle, 5)), 2)
        self.assertEqual(len(geo.douglas_peucker(wiggle, 1)), 3)

    def test_stays_within_tolerance(self):
        path = [(math.sin(i / 7) * 0.001, i * 0.0003) for i in range(200)]
        simple = geo.douglas_peucker(path, 8)
        self.assertLess(len(simple), len(path))
        self.assertTrue(all(geo.distance_to_polyline(p, simple) <= 8.5 for p in path))


class ResampleTest(unittest.TestCase):
    def test_even_spacing_and_endpoints(self):
        path = [(0.0, 0.0), (0.0, 0.01), (0.01, 0.01)]
        pts, dist = geo.resample(path, 11)
        self.assertEqual(pts[0], path[0])
        self.assertEqual(pts[-1], path[-1])
        self.assertAlmostEqual(dist[-1], geo.path_length(path), places=3)
        steps = [b - a for a, b in zip(dist, dist[1:])]
        self.assertTrue(all(abs(s - steps[0]) < 1e-6 for s in steps))


class AssembleTest(unittest.TestCase):
    A = [(0.0, 0.0), (0.0, 0.01)]
    B = [(0.0, 0.01), (0.0, 0.02)]
    C = [(0.0, 0.03), (0.0, 0.02)]  # stored backwards

    def test_chains_and_reverses(self):
        self.assertEqual(geo.assemble_ways([self.A, self.B, self.C]),
                         [(0.0, 0.0), (0.0, 0.01), (0.0, 0.02), (0.0, 0.03)])

    def test_order_independent(self):
        chain = geo.assemble_ways([self.C, self.A, self.B])
        self.assertEqual({chain[0], chain[-1]}, {(0.0, 0.0), (0.0, 0.03)})
        self.assertEqual(len(chain), 4)

    def test_gap_is_rejected(self):
        self.assertIsNone(geo.assemble_ways([self.A, [(1.0, 1.0), (1.0, 1.01)]]))

    def test_branch_is_rejected(self):
        spur = [(0.0, 0.01), (0.01, 0.01)]
        self.assertIsNone(geo.assemble_ways([self.A, self.B, spur]))


class PolygonTest(unittest.TestCase):
    SQUARE = [(0, 0), (0, 1), (1, 1), (1, 0)]

    def test_inside_outside(self):
        self.assertTrue(geo.point_in_polygon((0.5, 0.5), self.SQUARE))
        self.assertFalse(geo.point_in_polygon((1.5, 0.5), self.SQUARE))


if __name__ == "__main__":
    unittest.main()
