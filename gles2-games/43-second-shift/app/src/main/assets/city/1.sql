-- Split scripts on blank lines, never on trigger semicolons. All IDs are save-local.
CREATE TABLE city (
 save INTEGER PRIMARY KEY, tick INTEGER NOT NULL DEFAULT 0,
 shift INTEGER NOT NULL DEFAULT 0, snapshot BLOB
);

CREATE TABLE person (
 save INTEGER NOT NULL REFERENCES city, id INTEGER NOT NULL,
 name TEXT NOT NULL, job TEXT NOT NULL, PRIMARY KEY(save,id)
);

CREATE TABLE vehicle (
 save INTEGER NOT NULL REFERENCES city, id INTEGER NOT NULL, PRIMARY KEY(save,id)
);

CREATE TABLE occupancy (
 save INTEGER NOT NULL, vehicle INTEGER NOT NULL, seat INTEGER NOT NULL CHECK(seat IN (0,1)),
 occupant INTEGER NOT NULL, PRIMARY KEY(save,vehicle,seat), UNIQUE(save,occupant),
 FOREIGN KEY(save,vehicle) REFERENCES vehicle, FOREIGN KEY(save,occupant) REFERENCES person
);

CREATE TABLE duty (
 save INTEGER NOT NULL, person INTEGER NOT NULL, role TEXT NOT NULL
 CHECK(role IN ('desk','officer','review','clerk')),
 PRIMARY KEY(save,person,role), FOREIGN KEY(save,person) REFERENCES person
);

CREATE TABLE unit (
 save INTEGER NOT NULL, id INTEGER NOT NULL, officer INTEGER NOT NULL,
 PRIMARY KEY(save,id), UNIQUE(save,officer), FOREIGN KEY(save,officer) REFERENCES person
);

CREATE TABLE event (
 save INTEGER NOT NULL REFERENCES city, seq INTEGER NOT NULL, tick INTEGER NOT NULL CHECK(tick>=0),
 shift INTEGER NOT NULL CHECK(shift>=0), kind TEXT NOT NULL
 CHECK(kind IN ('SOURCE','CALLER','CORRECT','HANDOFF','ASSIGN','ACK','ARRIVE','CLEAR','CLOSE',
 'DRAFT','SUBMIT','RETURN','APPROVE','SUPPLEMENT','PARTY','PROPERTY','PUBLISH',
 'SAW','TOLD','INFER','RECEIPT','BULLETIN','SERVICE','REPAIRED')),
 incident INTEGER NOT NULL, actor INTEGER NOT NULL, subject INTEGER NOT NULL,
 detail TEXT NOT NULL CHECK(length(trim(detail)) BETWEEN 1 AND 4000),
 PRIMARY KEY(save,seq), FOREIGN KEY(save,actor) REFERENCES person
);

CREATE INDEX timeline ON event(save,incident,seq);

CREATE UNIQUE INDEX single_close ON event(save,incident) WHERE kind='CLOSE';

CREATE TRIGGER immutable_update BEFORE UPDATE ON event BEGIN
 SELECT RAISE(ABORT,'timeline is append only');
END;

CREATE TRIGGER immutable_delete BEFORE DELETE ON event BEGIN
 SELECT RAISE(ABORT,'timeline is append only');
END;

-- Only exact replays of an existing sequence are idempotent. Callbacks have their own seq.
CREATE TRIGGER retry BEFORE INSERT ON event WHEN EXISTS(
 SELECT 1 FROM event WHERE save=NEW.save AND seq=NEW.seq AND tick=NEW.tick AND shift=NEW.shift
 AND kind=NEW.kind AND incident=NEW.incident AND actor=NEW.actor AND subject=NEW.subject
 AND detail=NEW.detail) BEGIN
 SELECT RAISE(IGNORE);
END;

-- Source and call share an ID. Source event holds the author, initial location and time.
CREATE TABLE call (
 save INTEGER NOT NULL, id INTEGER NOT NULL CHECK(id>=0), source INTEGER NOT NULL,
 PRIMARY KEY(save,id), UNIQUE(save,source), FOREIGN KEY(save,source) REFERENCES event
);

CREATE TABLE caller (
 save INTEGER NOT NULL, seq INTEGER NOT NULL, incident INTEGER NOT NULL,
 speaker INTEGER NOT NULL, desk INTEGER NOT NULL, PRIMARY KEY(save,seq),
 FOREIGN KEY(save,seq) REFERENCES event, FOREIGN KEY(save,incident) REFERENCES call,
 FOREIGN KEY(save,speaker) REFERENCES person, FOREIGN KEY(save,desk) REFERENCES person
);

CREATE TABLE assignment (
 save INTEGER NOT NULL, incident INTEGER NOT NULL, unit INTEGER NOT NULL,
 state TEXT NOT NULL CHECK(state IN ('ASSIGN','ACK','ARRIVE','CLEAR')),
 seq INTEGER NOT NULL, PRIMARY KEY(save,incident,unit),
 FOREIGN KEY(save,incident) REFERENCES call, FOREIGN KEY(save,unit) REFERENCES unit,
 FOREIGN KEY(save,seq) REFERENCES event
);

CREATE UNIQUE INDEX available_unit ON assignment(save,unit) WHERE state<>'CLEAR';

CREATE TRIGGER source_retry BEFORE INSERT ON event WHEN NEW.kind='SOURCE' AND EXISTS(
 SELECT 1 FROM call c JOIN event e ON c.save=e.save AND c.source=e.seq
 WHERE c.save=NEW.save AND c.id=NEW.incident AND e.actor=NEW.actor AND e.subject=NEW.subject
 AND e.detail=NEW.detail) BEGIN
 SELECT RAISE(IGNORE);
END;

CREATE TRIGGER dispatch AFTER INSERT ON event WHEN NEW.kind IN
 ('SOURCE','CALLER','CORRECT','HANDOFF','ASSIGN','ACK','ARRIVE','CLEAR','CLOSE') BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM duty WHERE save=NEW.save AND role='desk'
 AND person=CASE WHEN NEW.kind IN ('SOURCE','CALLER') THEN NEW.subject ELSE NEW.actor END)
 AND NOT (NEW.kind IN ('ACK','ARRIVE','CLEAR') AND EXISTS(
 SELECT 1 FROM unit WHERE save=NEW.save AND id=NEW.subject AND officer=NEW.actor))
 THEN RAISE(ABORT,'desk or assigned officer required') END;
 INSERT INTO call SELECT NEW.save,NEW.incident,NEW.seq WHERE NEW.kind='SOURCE';
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM call WHERE save=NEW.save AND id=NEW.incident)
 OR EXISTS(SELECT 1 FROM event WHERE save=NEW.save AND incident=NEW.incident
 AND kind='CLOSE' AND seq<>NEW.seq) THEN RAISE(ABORT,'no open call') END;
 INSERT INTO caller SELECT NEW.save,NEW.seq,NEW.incident,NEW.actor,NEW.subject
 WHERE NEW.kind IN ('SOURCE','CALLER');
 INSERT INTO assignment SELECT NEW.save,NEW.incident,NEW.subject,NEW.kind,NEW.seq
 WHERE NEW.kind='ASSIGN';
 UPDATE assignment SET state=NEW.kind, seq=NEW.seq
 WHERE save=NEW.save AND incident=NEW.incident AND unit=NEW.subject AND
 ((state='ASSIGN' AND NEW.kind IN ('ACK','CLEAR')) OR
 (state='ACK' AND NEW.kind IN ('ARRIVE','CLEAR')) OR
 (state='ARRIVE' AND NEW.kind='CLEAR'));
 SELECT CASE WHEN NEW.kind IN ('ACK','ARRIVE','CLEAR') AND changes()<>1
 THEN RAISE(ABORT,'invalid unit transition') END;
 SELECT CASE WHEN NEW.kind='CLOSE' AND EXISTS(SELECT 1 FROM assignment
 WHERE save=NEW.save AND incident=NEW.incident AND state<>'CLEAR')
 THEN RAISE(ABORT,'clear all units first') END;
END;

-- Negative report IDs are walk-ins. Narrative, author and time live on the immutable event.
CREATE TABLE report (
 save INTEGER NOT NULL, id INTEGER NOT NULL, incident INTEGER, officer INTEGER NOT NULL,
 PRIMARY KEY(save,id), UNIQUE(save,incident),
 FOREIGN KEY(save,incident) REFERENCES call, FOREIGN KEY(save,officer) REFERENCES person
);

CREATE TABLE revision (
 save INTEGER NOT NULL, report INTEGER NOT NULL, number INTEGER NOT NULL,
 seq INTEGER NOT NULL, PRIMARY KEY(save,report,number), UNIQUE(save,seq),
 FOREIGN KEY(save,report) REFERENCES report, FOREIGN KEY(save,seq) REFERENCES event
);

CREATE VIEW latest AS
 SELECT r.save,r.id,r.officer,v.number,e.kind FROM report r
 LEFT JOIN revision v ON r.save=v.save AND r.id=v.report AND v.number=(
 SELECT max(number) FROM revision WHERE save=r.save AND report=r.id)
 LEFT JOIN event e ON v.save=e.save AND v.seq=e.seq;

CREATE TABLE release (
 save INTEGER NOT NULL, report INTEGER NOT NULL, revision INTEGER NOT NULL, seq INTEGER NOT NULL,
 PRIMARY KEY(save,seq), FOREIGN KEY(save,report,revision) REFERENCES revision,
 FOREIGN KEY(save,seq) REFERENCES event
);

CREATE TRIGGER review AFTER INSERT ON event WHEN NEW.kind IN
 ('DRAFT','SUBMIT','RETURN','APPROVE','SUPPLEMENT','PUBLISH') BEGIN
 INSERT INTO report SELECT NEW.save,NEW.incident,
 CASE WHEN NEW.incident>=0 THEN NEW.incident END,NEW.actor WHERE NEW.kind='DRAFT' AND NEW.subject=0;
 SELECT CASE WHEN NOT EXISTS(
 SELECT 1 FROM latest l JOIN duty d ON d.save=l.save AND d.person=NEW.actor
 WHERE l.save=NEW.save AND l.id=NEW.incident AND coalesce(l.number,0)=NEW.subject AND (
 (l.officer=NEW.actor AND d.role='officer' AND (
 (l.number IS NULL AND NEW.kind='DRAFT') OR
 (l.kind IN ('DRAFT','RETURN') AND NEW.kind IN ('DRAFT','SUBMIT')) OR
 (l.kind IN ('APPROVE','SUPPLEMENT') AND NEW.kind='SUPPLEMENT'))) OR
 (d.role='review' AND l.kind='SUBMIT' AND NEW.kind IN ('RETURN','APPROVE')) OR
 (d.role='clerk' AND l.kind IN ('APPROVE','SUPPLEMENT') AND NEW.kind='PUBLISH')))
 THEN RAISE(ABORT,'stale revision, invalid state or wrong author') END;
 INSERT INTO revision SELECT NEW.save,NEW.incident,NEW.subject+1,NEW.seq WHERE NEW.kind<>'PUBLISH';
 INSERT INTO release SELECT NEW.save,NEW.incident,NEW.subject,NEW.seq WHERE NEW.kind='PUBLISH';
END;

-- subject identifies the person or car. -1 records an unresolved description.
CREATE TABLE party (
 save INTEGER NOT NULL, report INTEGER NOT NULL, seq INTEGER NOT NULL, person INTEGER,
 PRIMARY KEY(save,seq), FOREIGN KEY(save,report) REFERENCES report,
 FOREIGN KEY(save,person) REFERENCES person, FOREIGN KEY(save,seq) REFERENCES event
);

CREATE TABLE property (
 save INTEGER NOT NULL, report INTEGER NOT NULL, seq INTEGER NOT NULL, car INTEGER,
 PRIMARY KEY(save,seq), FOREIGN KEY(save,report) REFERENCES report,
 FOREIGN KEY(save,car) REFERENCES vehicle, FOREIGN KEY(save,seq) REFERENCES event
);

CREATE TRIGGER involvement AFTER INSERT ON event WHEN NEW.kind IN ('PARTY','PROPERTY') BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM latest WHERE save=NEW.save AND id=NEW.incident
 AND officer=NEW.actor AND kind IN ('DRAFT','RETURN')) THEN RAISE(ABORT,'draft owner required') END;
 INSERT INTO party SELECT NEW.save,NEW.incident,NEW.seq,nullif(NEW.subject,-1) WHERE NEW.kind='PARTY';
 INSERT INTO property SELECT NEW.save,NEW.incident,NEW.seq,nullif(NEW.subject,-1) WHERE NEW.kind='PROPERTY';
END;
