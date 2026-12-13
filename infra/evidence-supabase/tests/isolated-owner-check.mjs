// Run with a temporary local installation of @electric-sql/pglite, never a connection URL.
import { PGlite } from '@electric-sql/pglite'
import { pgcrypto } from '@electric-sql/pglite/contrib/pgcrypto'
import { readFileSync } from 'node:fs'
import assert from 'node:assert/strict'

const read = name => readFileSync('infra/evidence-supabase/' + name, 'utf8')
const db = new PGlite({ extensions: { pgcrypto } })
const owner = '11111111-1111-1111-1111-111111111111'
const other = '22222222-2222-2222-2222-222222222222'
const artifact = 'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa'
const second = 'bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb'
const hash = 'a'.repeat(64)
const denied = async (text, code) => assert.rejects(db.exec(text), err => err.code === code)
try {
    await db.exec(`
        create role anon; create role authenticated;
        create schema auth; create table auth.users(id uuid primary key);
        create function auth.uid() returns uuid language sql stable as
          $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
        grant usage on schema auth to anon, authenticated;
        create schema storage;
        create table storage.objects(name text, bucket_id text, owner_id text);
        create table storage.buckets(id text primary key, name text, public boolean, file_size_limit bigint);
        create function storage.foldername(text) returns text[] language sql as $$ select string_to_array($1, '/') $$;
    `)
    await db.exec(read('tests/canonical_revision_rls_smoke.sql'))
    console.log('PASS existing rollback smoke')
    for (const migration of ['20260912_evidence_store', '20260912_evidence_store_followup',
        '20260916_canonical_revision_store', '20261003_fix_canonical_revision_owner_rls']) {
        await db.exec(read('migrations/' + migration + '.sql'))
        console.log('PASS isolated SQL', migration)
    }
    await db.exec(`
        insert into auth.users values ('${owner}'), ('${other}');
        grant select, insert on public.canonical_artifacts,public.canonical_revisions to authenticated;
        select set_config('request.jwt.claim.sub','${owner}',false);
        set role authenticated;
        insert into public.canonical_artifacts(id,owner_id,canonical_sha256,manifest_sha256,bundle_fingerprint,schema_version,mode,canonical_json,manifest_json)
        values ('${artifact}','${owner}','${hash}','${hash}','${hash}','v5','purchase','{}','{}'),
               ('${second}','${owner}','${hash}','${hash}','${'b'.repeat(64)}','v5','purchase','{}','{}');
    `)
    const insert = (id, seq, parent, sha = hash, user = owner) => `
        insert into public.canonical_revisions(owner_id,canonical_artifact_id,revision_seq,parent_revision_id,canonical_sha256,canonical_json,schema_version,mode,validation_status)
        values ('${user}','${id}',${seq},${parent ? "'"+parent+"'" : "null"},'${sha}','{}','v5','purchase','valid') returning id`
    const parent = (await db.query(insert(artifact, 1))).rows[0].id
    await db.exec(insert(artifact, 2, parent))
    await denied(insert(second, 2, parent), '23503')
    await denied(insert(artifact, 3, parent, 'malformed'), '23514')
    await denied(insert(artifact, 2, parent, 'b'.repeat(64)), '23505')
    // Distinguish uniqueness from integrity. The current SQL does not hash canonical_json.
    // A future integrity constraint may safely reject this completely synthetic revision.
    await db.exec('begin')
    try {
        await db.exec(insert(artifact, 3, parent, 'c'.repeat(64)))
        console.log('LIMIT new sequence accepted with an unrelated well-formed digest')
    } catch (error) {
        if (error.code !== '23514') throw error
        console.log('PASS new sequence rejected on content check')
    } finally {
        await db.exec('rollback')
    }
    await db.exec(`select set_config('request.jwt.claim.sub','${other}',false)`)
    assert.equal((await db.query('select id from public.canonical_revisions')).rows.length, 0)
    await denied(insert(artifact, 3, parent, hash, other), '42501')
    await db.exec('reset role; set role anon')
    await denied(insert(artifact, 3, parent), '42501')
    console.log('PASS owner insert, parent FK, malformed hash, changed hash on duplicate sequence, other owner, anon')
} finally {
    await db.close()
}

const nutrition = new PGlite()
try {
    await nutrition.exec(`
        create role anon; create role authenticated;
        create schema auth;
        create function auth.uid() returns uuid language sql stable as
          $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
        grant usage on schema auth to anon, authenticated;
        create table nutrition_foods(id text primary key, owner_id text, visibility text, kind text,
          source_type text, deleted_at timestamptz);
        create table nutrition_canonical_imports(id uuid primary key, owner_id text,
          nutrition_food_id text, user_verified boolean, input_contract text, projection_source_type text, provenance jsonb);
        insert into nutrition_foods values ('fixture','${owner}','private','external_menu','food_image_estimate',null);
        insert into nutrition_canonical_imports values ('${artifact}','${owner}','fixture',true,
          'food-estimate.v1','food_image_estimate','{"purchase_record_client_key":"r","purchase_line_key":"l","nutrition_client_key":"n"}');
    `)
    await nutrition.exec(readFileSync('integrations/fitness/supabase/migrations/20261013100505_private_ocr_purchase_nutrition_link.sql','utf8'))
    const rpc = `select link_private_ocr_purchase_nutrition_v1('${artifact}','fixture','n','r','l','${artifact}','${second}','${other}','${owner}') as link`
    await nutrition.exec(`select set_config('request.jwt.claim.sub','${owner}',false); set role authenticated`)
    const first = (await nutrition.query(rpc)).rows[0].link
    assert.equal(first.visibility, 'private')
    assert.equal((await nutrition.query(rpc)).rows[0].link.link_id, first.link_id)
    await assert.rejects(nutrition.exec(rpc.replace("'l'", "'x'")), { code: '22023' })
    await nutrition.exec(`select set_config('request.jwt.claim.sub','${other}',false)`)
    assert.equal((await nutrition.query('select id from nutrition_private_purchase_links')).rows.length, 0)
    await assert.rejects(nutrition.exec(rpc), { code: '42501' })
    await nutrition.exec('reset role; set role anon')
    await assert.rejects(nutrition.exec(rpc), { code: '42501' })
    console.log('PASS isolated nutrition migration, private link, repeat, invalid source, other owner, anon')
} finally {
    await nutrition.close()
}
