FROM python:3.12-slim
WORKDIR /diag
RUN pip install --no-cache-dir playwright==1.56.0
COPY check.py /diag/check.py
CMD ["python", "-u", "/diag/check.py"]
