"""Décodage d'une polyline encodée sans dépendance externe."""

def decode(encoded: str, precision: int = 5):
    points = []
    index = 0
    lat = 0
    lng = 0
    while index < len(encoded):
        for is_latitude in (True, False):
            shift = 0
            result = 0
            while True:
                byte = ord(encoded[index]) - 63
                index += 1
                result |= (byte & 0x1F) << shift
                shift += 5
                if byte < 0x20:
                    break
            d = ~(result >> 1) if (result & 1) else (result >> 1)
            if is_latitude:
                lat += d
            else:
                lng += d
        factor = 10**precision
        points.append((lat / factor, lng / factor))
    return points
