FROM python:3.12-alpine

RUN addgroup -S stats && adduser -S stats -G stats \
    && mkdir -p /data && chown -R stats:stats /data

WORKDIR /app
COPY app.py /app/app.py

USER stats
EXPOSE 8080

CMD ["python3", "/app/app.py"]
