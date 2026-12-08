create table processed_quotation_events (
    event_id uuid primary key,
    quotation_id uuid not null,
    processed_at timestamp with time zone not null
);
create index processed_quotation_events_quotation_idx
    on processed_quotation_events(quotation_id);
