"""Décodage d'une polyline encodée (algorithme Google, précision 1e5) sans dépendance externe."""

def decode(encoded: str):
    points = []
    index = 0
    lat = 0
    lng = 0
    while index < len(encoded):
        for coord in (lat, lng):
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
            if coord is lat:
                lat += d
            else:
                lng += d
        points.append((lat / 1e5, lng / 1e5))
    return points