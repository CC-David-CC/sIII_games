ALTER TABLE city ADD COLUMN generation INTEGER NOT NULL DEFAULT 0;

CREATE TABLE service (
 save INTEGER NOT NULL, seq INTEGER NOT NULL, car INTEGER NOT NULL,
 worker INTEGER NOT NULL, destination TEXT NOT NULL, appointment INTEGER NOT NULL,
 cost INTEGER NOT NULL CHECK(cost>=0), completed INTEGER,
 PRIMARY KEY(save,seq), FOREIGN KEY(save,seq) REFERENCES event,
 FOREIGN KEY(save,completed) REFERENCES event, FOREIGN KEY(save,car) REFERENCES vehicle,
 FOREIGN KEY(save,worker) REFERENCES person
);

CREATE UNIQUE INDEX one_booking ON service(save,car) WHERE completed IS NULL;

CREATE TRIGGER garage AFTER INSERT ON event WHEN NEW.kind IN ('SERVICE','REPAIRED') BEGIN
 SELECT CASE WHEN NEW.kind='SERVICE' AND EXISTS(SELECT 1 FROM occupancy
 WHERE save=NEW.save AND vehicle=NEW.subject) THEN RAISE(ABORT,'exit car first') END;
 INSERT INTO service SELECT NEW.save,NEW.seq,NEW.subject,NEW.actor,NEW.detail,
 NEW.tick+3600,75,NULL WHERE NEW.kind='SERVICE';
 UPDATE service SET completed=NEW.seq WHERE NEW.kind='REPAIRED' AND save=NEW.save
 AND car=NEW.subject AND worker=NEW.actor AND completed IS NULL AND NEW.tick>=appointment;
 SELECT CASE WHEN NEW.kind='REPAIRED' AND changes()<>1
 THEN RAISE(ABORT,'no matching garage booking') END;
END;

CREATE TRIGGER available_car BEFORE INSERT ON occupancy WHEN EXISTS(
 SELECT 1 FROM service WHERE save=NEW.save AND car=NEW.vehicle AND completed IS NULL)
 BEGIN SELECT RAISE(ABORT,'car in service'); END;

-- The attributed delivery itself is a fact. Link the last matching sender's message if available.
CREATE VIEW receipt AS
 SELECT e.save,e.seq,e.actor AS recipient,e.subject AS sender,e.tick AS received_tick,
 e.detail AS message,(SELECT max(s.seq) FROM event s WHERE s.save=e.save AND s.incident=e.incident
 AND s.seq<e.seq AND s.tick<=e.tick AND s.actor=e.subject AND s.kind IN
 ('SOURCE','CALLER','CORRECT','HANDOFF','ASSIGN','PUBLISH') AND s.detail=e.detail) AS sent
 FROM event e WHERE e.kind='RECEIPT';

CREATE TRIGGER causal_receipt AFTER INSERT ON event WHEN NEW.kind='RECEIPT'
 AND (SELECT sent FROM receipt WHERE save=NEW.save AND seq=NEW.seq) IS NULL BEGIN
 SELECT RAISE(ABORT,'no matching earlier message');
END;

CREATE INDEX inbox ON event(save,actor,seq);

CREATE VIEW experience AS SELECT save,seq,incident,tick,actor,subject,kind,detail
 FROM event WHERE kind IN ('SAW','TOLD','INFER','RECEIPT','BULLETIN');

CREATE VIEW bulletin AS SELECT r.save,r.report,r.revision,e.tick,e.detail AS public_text
 FROM release r JOIN event e ON e.save=r.save AND e.seq=r.seq;
