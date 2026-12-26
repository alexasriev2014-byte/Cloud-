-- GH7ST CLOUD private per-user Storage policies
-- Create a PRIVATE bucket named gh7st-cloud in Supabase Dashboard > Storage first.
-- Run this in Supabase SQL Editor. If you choose another bucket name, replace it below.

drop policy if exists "GH7ST read own files" on storage.objects;
drop policy if exists "GH7ST upload own files" on storage.objects;
drop policy if exists "GH7ST update own files" on storage.objects;
drop policy if exists "GH7ST delete own files" on storage.objects;

create policy "GH7ST read own files"
on storage.objects for select
to authenticated
using (
  bucket_id = 'gh7st-cloud'
  and (storage.foldername(name))[1] = auth.uid()::text
);

create policy "GH7ST upload own files"
on storage.objects for insert
to authenticated
with check (
  bucket_id = 'gh7st-cloud'
  and (storage.foldername(name))[1] = auth.uid()::text
);

create policy "GH7ST update own files"
on storage.objects for update
to authenticated
using (
  bucket_id = 'gh7st-cloud'
  and (storage.foldername(name))[1] = auth.uid()::text
)
with check (
  bucket_id = 'gh7st-cloud'
  and (storage.foldername(name))[1] = auth.uid()::text
);

create policy "GH7ST delete own files"
on storage.objects for delete
to authenticated
using (
  bucket_id = 'gh7st-cloud'
  and (storage.foldername(name))[1] = auth.uid()::text
);
