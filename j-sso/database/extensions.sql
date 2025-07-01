--liquibase formatted sql

--changeset tarasevich_md:extensions-1
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";