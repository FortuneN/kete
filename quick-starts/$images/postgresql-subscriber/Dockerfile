# PostgreSQL LISTEN Subscriber - Listens for notifications and prints EVENT-RECEIVED marker
FROM postgres:17-alpine

# Copy the subscriber script
COPY subscribe.sh /subscribe.sh
RUN chmod +x /subscribe.sh

ENTRYPOINT ["/subscribe.sh"]
