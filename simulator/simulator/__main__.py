"""Point d'entrée CLI du simulateur : flux en direct ou historique."""

from __future__ import annotations

import argparse
import sys

from .generator import Simulator
from .injector import PositionInjector


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="simulator",
                                     description="Simulateur GPS Smart Fleet (données « simulé »)")
    sub = parser.add_subparsers(dest="command", required=True)

    p_run = sub.add_parser("run", help="Flux de positions en direct")
    p_run.add_argument("--vehicles", type=int, default=None)
    p_run.add_argument("--frequency", type=int, default=None)
    p_run.add_argument("--no-inject", action="store_true", help="Génère sans envoyer vers l'API")

    p_hist = sub.add_parser("history", help="Génère un historique multi-semaines (JSONL)")
    p_hist.add_argument("--weeks", type=int, default=None)
    p_hist.add_argument("--output", default="simulation_history.jsonl")
    return parser


def main(argv=None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    sim = Simulator.from_env()

    if args.command == "run":
        vehicles = args.vehicles or sim.config.vehicles
        frequency = args.frequency or sim.config.frequency_sec
        injector = None if args.no_inject else PositionInjector(sim.config)

        def send(pos):
            if injector:
                injector.send(pos)

        print(f"[SIMULÉ] Démarrage flux : {vehicles} véhicules, une position tous les {frequency}s")
        try:
            sim.run_live(vehicles=vehicles, frequency_sec=frequency, send=send)
        except KeyboardInterrupt:
            print("\n[SIMULÉ] Arrêt du simulateur")
            return 0

    elif args.command == "history":
        sim.generate_history(weeks=args.weeks, output=args.output)

    return 0


if __name__ == "__main__":
    sys.exit(main())