-- =============================================================================
-- Cyber AI - Phase 4: Persistent Conversations & Messages Schema + Strict RLS
-- Run this SQL in Supabase Dashboard -> SQL Editor
-- =============================================================================

create extension if not exists pgcrypto;

-- 1. Conversations table
create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    title text not null check (char_length(trim(title)) > 0 and char_length(title) <= 200),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- 2. Messages table
create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    user_id uuid not null default auth.uid() references auth.users(id) on delete cascade,
    role text not null check (role in ('user', 'assistant')),
    content text not null check (char_length(trim(content)) > 0),
    created_at timestamptz not null default now()
);

-- 3. Indexes for fast per-user ordering and conversation message retrieval
create index if not exists idx_conversations_user_updated
    on public.conversations (user_id, updated_at desc);

create index if not exists idx_messages_conversation_created
    on public.messages (conversation_id, created_at asc);

create index if not exists idx_messages_user_id
    on public.messages (user_id);

-- 4. Automatic updated_at triggers
create or replace function public.set_conversation_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.updated_at = now();
    return new;
end;
$$;

drop trigger if exists trg_conversations_updated_at on public.conversations;
create trigger trg_conversations_updated_at
before update on public.conversations
for each row
execute function public.set_conversation_updated_at();

create or replace function public.touch_conversation_on_message_insert()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    update public.conversations
    set updated_at = now()
    where id = new.conversation_id
      and user_id = new.user_id;
    return new;
end;
$$;

drop trigger if exists trg_messages_touch_conversation on public.messages;
create trigger trg_messages_touch_conversation
after insert on public.messages
for each row
execute function public.touch_conversation_on_message_insert();

-- 5. Row Level Security (RLS)
alter table public.conversations enable row level security;
alter table public.conversations force row level security;

alter table public.messages enable row level security;
alter table public.messages force row level security;

-- Conversations policies: user can ONLY access their own conversations
drop policy if exists "conversations_select_own" on public.conversations;
create policy "conversations_select_own"
on public.conversations
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "conversations_insert_own" on public.conversations;
create policy "conversations_insert_own"
on public.conversations
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "conversations_update_own" on public.conversations;
create policy "conversations_update_own"
on public.conversations
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

drop policy if exists "conversations_delete_own" on public.conversations;
create policy "conversations_delete_own"
on public.conversations
for delete
to authenticated
using (auth.uid() = user_id);

-- Messages policies: user can ONLY access messages they own AND inside conversations they own
drop policy if exists "messages_select_own" on public.messages;
create policy "messages_select_own"
on public.messages
for select
to authenticated
using (
    auth.uid() = user_id
    and exists (
        select 1
        from public.conversations c
        where c.id = conversation_id
          and c.user_id = auth.uid()
    )
);

drop policy if exists "messages_insert_own" on public.messages;
create policy "messages_insert_own"
on public.messages
for insert
to authenticated
with check (
    auth.uid() = user_id
    and exists (
        select 1
        from public.conversations c
        where c.id = conversation_id
          and c.user_id = auth.uid()
    )
);

drop policy if exists "messages_update_own" on public.messages;
create policy "messages_update_own"
on public.messages
for update
to authenticated
using (auth.uid() = user_id)
with check (
    auth.uid() = user_id
    and exists (
        select 1
        from public.conversations c
        where c.id = conversation_id
          and c.user_id = auth.uid()
    )
);

drop policy if exists "messages_delete_own" on public.messages;
create policy "messages_delete_own"
on public.messages
for delete
to authenticated
using (
    auth.uid() = user_id
    and exists (
        select 1
        from public.conversations c
        where c.id = conversation_id
          and c.user_id = auth.uid()
    )
);

-- =============================================================================
-- 6. User Learning Progress Sync Table + Strict RLS
-- =============================================================================
create table if not exists public.user_learning_progress (
    user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
    skill_level text not null default 'intermediate' check (skill_level in ('beginner', 'intermediate', 'expert')),
    default_mode text not null default 'auto' check (default_mode in ('auto', 'learn', 'research', 'code_review', 'expert')),
    completed_lesson_ids jsonb not null default '[]'::jsonb,
    quiz_best_scores jsonb not null default '{}'::jsonb,
    pinned_conversation_ids jsonb not null default '[]'::jsonb,
    bookmarked_message_ids jsonb not null default '[]'::jsonb,
    updated_at timestamptz not null default now()
);

alter table public.user_learning_progress
    add column if not exists pinned_conversation_ids jsonb not null default '[]'::jsonb,
    add column if not exists bookmarked_message_ids jsonb not null default '[]'::jsonb;

drop trigger if exists trg_user_learning_progress_updated_at on public.user_learning_progress;
create trigger trg_user_learning_progress_updated_at
before update on public.user_learning_progress
for each row
execute function public.set_conversation_updated_at();

alter table public.user_learning_progress enable row level security;
alter table public.user_learning_progress force row level security;

drop policy if exists "learning_progress_select_own" on public.user_learning_progress;
create policy "learning_progress_select_own"
on public.user_learning_progress
for select
to authenticated
using (auth.uid() = user_id);

drop policy if exists "learning_progress_insert_own" on public.user_learning_progress;
create policy "learning_progress_insert_own"
on public.user_learning_progress
for insert
to authenticated
with check (auth.uid() = user_id);

drop policy if exists "learning_progress_update_own" on public.user_learning_progress;
create policy "learning_progress_update_own"
on public.user_learning_progress
for update
to authenticated
using (auth.uid() = user_id)
with check (auth.uid() = user_id);

drop policy if exists "learning_progress_delete_own" on public.user_learning_progress;
create policy "learning_progress_delete_own"
on public.user_learning_progress
for delete
to authenticated
using (auth.uid() = user_id);
