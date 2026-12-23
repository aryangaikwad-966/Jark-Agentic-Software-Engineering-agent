ALTER TABLE agent_traces
ADD COLUMN observation TEXT,
ADD COLUMN metadata JSON;
