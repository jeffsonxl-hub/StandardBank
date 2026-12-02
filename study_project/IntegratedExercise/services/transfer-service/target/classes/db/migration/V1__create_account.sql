CREATE TABLE account (
                         id UUID PRIMARY KEY,
                         owner_sub VARCHAR(255) NOT NULL,
                         display_name VARCHAR(100) NOT NULL,
                         currency VARCHAR(3) NOT NULL CHECK (currency = 'CNY'),
                         balance NUMERIC(18, 2) NOT NULL CHECK (balance >= 0),
                         status VARCHAR(16) NOT NULL
                             CHECK (status IN ('ACTIVE', 'FROZEN'))
);