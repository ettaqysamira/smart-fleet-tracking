"""Tests des injections d'anomalies (déterministes avec graine)."""

import random

from simulator.anomalies import (
    AnomalyRates,
    choose_anomalies,
    inject_deviation,
    inject_speeding,
    inject_stop,
)


def test_exces_de_vitesse_multiplie_la_plage():
    speeds = [40.0] * 20
    inject_speeding(speeds, start=5, length=5, factor=1.7)
    assert speeds[4] == 40.0
    assert speeds[5] == 68.0
    assert speeds[9] == 68.0
    assert speeds[10] == 40.0


def test_arret_repete_la_position():
    positions = [{"deviceId": "SIM-000", "lat": 33.6 + i * 0.001, "speedKmh": 40.0} for i in range(20)]
    inject_stop(positions, start=10, duration_minutes=10, interval_sec=10)
    assert positions[10]["speedKmh"] == 0.0
    assert positions[10]["lat"] == positions[9]["lat"]
    assert positions[19]["speedKmh"] == 0.0


def test_deviation_decale_le_point():
    points = [(33.6285, -7.6050), (33.6280, -7.6040), (33.6275, -7.6030)]
    dev = inject_deviation(points, idx=1, offset_m=400.0)
    assert dev[1] != points[1]
    assert abs(dev[1][0] - points[1][0]) > 0.001


def test_aleatoire_reproductible_avec_graine():
    a = choose_anomalies(random.Random(123), AnomalyRates(50, 50, 50, 50))
    b = choose_anomalies(random.Random(123), AnomalyRates(50, 50, 50, 50))
    assert a == b


def test_taux_zero_ne_declenche_rien():
    for _ in range(50):
        assert choose_anomalies(random.Random(), AnomalyRates(0, 0, 0, 0)) == {
            "speeding": False, "stop": False, "deviation": False, "signal_loss": False
        }