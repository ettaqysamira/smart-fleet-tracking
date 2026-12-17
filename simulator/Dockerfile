# syntax=docker/dockerfile:1
FROM python:3.11-slim
WORKDIR /app
COPY simulator/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY simulator/simulator ./simulator
COPY data/config/fleet-demo.json ./config/fleet-demo.json
ENV PYTHONUNBUFFERED=1
CMD ["python3", "-m", "simulator", "run"]
