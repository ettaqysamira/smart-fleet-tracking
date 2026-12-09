# syntax=docker/dockerfile:1
FROM python:3.11-slim
WORKDIR /app
COPY services/routing-ai-service/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY services/routing-ai-service/app ./app
ENV PYTHONUNBUFFERED=1
EXPOSE 8004
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD python3 -c "import urllib.request; urllib.request.urlopen('http://localhost:8004/health')" || exit 1
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8004"]
