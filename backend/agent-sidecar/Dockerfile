FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
WORKDIR /app
RUN groupadd --gid 10003 aetherpolicy && useradd --create-home --uid 10001 --gid 10003 agent
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY health_server.py egress_policy.py egress_proxy.py task_policy.py ./
USER 10001
EXPOSE 8090 8888
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 CMD ["python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8090/health', timeout=2)"]
CMD ["python", "health_server.py"]
