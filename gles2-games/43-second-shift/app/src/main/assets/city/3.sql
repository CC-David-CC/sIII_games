-- Changed only on model installation. Generation and rollback bytes commit with the city.
CREATE TABLE policy_pair (
 save INTEGER PRIMARY KEY REFERENCES city, generation INTEGER NOT NULL CHECK(generation>0),
 bundle BLOB NOT NULL
);
