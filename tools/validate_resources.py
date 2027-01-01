"""Validate packaged data independently of Gradle and catch known migration regressions."""
from pathlib import Path
import hashlib, json, re, sys

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
errors = []
def check(condition, message):
    if not condition: errors.append(message)
def unique(pairs):
    result = {}
    for key, value in pairs:
        if key in result: raise ValueError(f'duplicate key: {key}')
        result[key] = value
    return result
def walk(value):
    if isinstance(value, dict):
        yield value
        for child in value.values():yield from walk(child)
    elif isinstance(value, list):
        for child in value:yield from walk(child)
data = {}
for path in RES.rglob('*.json'):
    try:
        document = json.loads(path.read_text(encoding='utf-8'), object_pairs_hook=unique)
        decoded = json.dumps(document, ensure_ascii=False)
        check(not any(marker in decoded for marker in ('\u00c2\u00a7', '\u00e2\u02c6\u2019', '\ufffd')),
              f'{path.relative_to(ROOT)}: garbled text encoding')
        data[path] = document
    except (ValueError, UnicodeError) as error:
        errors.append(f'{path.relative_to(ROOT)}: {error}')
powers_dir = RES / 'data/andromeda_origins/powers'
powers = {f'andromeda_origins:{p.relative_to(powers_dir).as_posix()[:-5]}':v for p,v in data.items() if p.is_relative_to(powers_dir)}
origins = [(p,v) for p,v in data.items() if p.is_relative_to(RES/'data/andromeda_origins/origins')]
check(len(powers)==215, f'Expected 215 active root powers, found {len(powers)}')
check(len(origins)==27, f'Expected 27 Origins, found {len(origins)}')
human_hp = powers.get('andromeda_origins:humanity/passives', {}).get('hp', {}).get('modifier', {})
check(human_hp.get('attribute') == 'minecraft:generic.max_health' and
      human_hp.get('operation') == 'add_base_early' and human_hp.get('amount') == -2,
      'Humanity must have nine hearts (18 HP) before other mod/equipment modifiers')
# Recovery is explicitly scoped: broad modifiers also accelerate channel/cost clocks.
recovery = powers['andromeda_origins:common/champion_cooldowns']
recovery_nodes = [n for n in walk(recovery) if n.get('type') == 'apoli:modify_resource_change']
check(recovery.get('type') in ('origins:multiple', 'apoli:multiple') and bool(recovery_nodes),
      'Champion recovery must contain targeted modifiers')
check(all(n.get('resource', '').startswith('andromeda_origins:') and
          n.get('resources') is False and n.get('cooldowns') is True for n in recovery_nodes),
      'Champion recovery must never modify all cooldowns or plain resources')
recovery_ids = [n['resource'] for n in recovery_nodes]
check(len(set(recovery_ids)) == len(recovery_ids), 'Champion recovery must not stack duplicate targets')
champ_primary = powers['andromeda_origins:champion/fenrkin_primary']
check('andromeda_origins:champion/fenrkin_primary_active2' not in recovery_ids and
      abs(champ_primary['active2']['cooldown'] * champ_primary['mark']['max'] / 20 - 5) < 0.001,
      'Champion Fenrkin marking must retain its five-second unaccelerated channel')
champ_secondary = powers['andromeda_origins:champion/fenrkin_secondary']
clock = champ_secondary['soundcooldown']
clock_tick = champ_secondary['soundcooldown_tick']
check(clock['type'] in ('origins:resource', 'apoli:resource') and
      abs(clock['max'] * clock_tick['interval'] / abs(clock_tick['entity_action']['change']) / 20 - 1) < 0.001,
      'Champion Fenrkin stamina drain must use an independent one-second clock')
# Diets retain stable power IDs but must never block ordinary food consumption.
diets = ('common/diet_carnivore','common/diet_pescatarian','common/diet_vegetarian','common/diet_raw','siren/diet_carnivore')
for diet in diets:
    definition = powers['andromeda_origins:' + diet]
    check(not any(n.get('type') in ('origins:prevent_item_use','apoli:prevent_item_use') for n in walk(definition)), f'{diet}: hard food restriction remains')
    penalty = definition['restriction']
    check(penalty.get('type') == 'origins:modify_food' and penalty.get('food_modifier') == {'operation': 'multiply_total_multiplicative', 'amount': -0.75}, f'{diet}: incorrect off-diet nourishment')
    check(penalty['item_condition'] == definition['tooltip']['item_condition'], f'{diet}: tooltip differs from applied diet')
    # Apoli calculates saturation using the modified whole-point nutrition.
    check(not {'saturation_modifier', 'saturation_modifiers', 'food_modifiers'}.intersection(penalty),
          f'{diet}: extra modifiers would compound the dietary penalty')
    check({'type': 'origins:ingredient', 'ingredient': {'tag': 'origins:ignore_diet'}, 'inverted': True}
          in penalty['item_condition']['conditions'], f'{diet}: diet exemptions missing')

for power_id, definition in powers.items():
    for node in walk(definition):
        if node.get('type') in ('origins:modify_food', 'apoli:modify_food'):
            check(power_id.removeprefix('andromeda_origins:') in diets and node is definition.get('restriction'),
                  f'{power_id}: food values must only change through the off-diet restriction')

known = set(powers)
for identifier, definition in powers.items():
    if definition.get('type') in ('origins:multiple','apoli:multiple'):
        known.update(f'{identifier}_{key}' for key,value in definition.items() if isinstance(value,dict) and 'type' in value)
for path,origin in origins:
    check(bool(origin.get('tags')), f'{path.name}: missing native Origin tags')
    for power in origin.get('powers',[]):
        if power.startswith('andromeda_origins:'):check(power in known,f'{path.name}: missing {power}')
for path,definition in data.items():
    for node in walk(definition):
        kind = node.get('type','')
        if kind in ('origins:feed','apoli:feed'):
            check('food' in node and 'nutrition' not in node,f'{path.name}: obsolete feed schema')
        if kind in ('origins:invulnerability','apoli:invulnerability'):
            check('damage_condition' in node,f'{path.name}: missing invulnerability condition')
        for key in ('resource','power','set'):
            identifier=node.get(key)
            if isinstance(identifier,str) and identifier.startswith('*:') and '*' not in identifier[2:]:
                identifier='andromeda_origins:'+identifier[2:]
            if isinstance(identifier,str) and identifier.startswith('andromeda_origins:'):
                check(identifier in known,f'{path.relative_to(RES)}: missing {key} {identifier}')
        command=node.get('command','')
        if isinstance(command,str):
            check('tp @s @p[tag=mantileap' not in command,f'{path.name}: unsafe caster selection')
            for name in re.findall(r'\bfunction\s+andromeda_origins:([\w/.-]+)',command):
                check((RES/f'data/andromeda_origins/function/{name}.mcfunction').exists(), f'{path.name}: missing function {name}')
# Follow the Gorgon power graph, including granted powers and multiple-power children.
# Both variants must remain free of wall climbing.
def root_power(identifier):
    if identifier.startswith('*:'):
        identifier = 'andromeda_origins:' + identifier[2:]
    if identifier in powers: return identifier
    return next((root for root in sorted(powers, key=len, reverse=True)
                 if identifier.startswith(root + '_')), None)

for path,origin in origins:
    if path.stem not in ('gorgon', 'champion_gorgon'): continue
    pending = list(origin.get('powers', []))
    visited = set()
    while pending:
        identifier = pending.pop()
        check('climb' not in identifier.lower(), f'{path.stem}: climbing power reference {identifier}')
        root = root_power(identifier)
        if root is None or root in visited: continue
        visited.add(root)
        for node in walk(powers[root]):
            check(node.get('type') not in ('origins:climbing', 'apoli:climbing'),
                  f'{path.stem}: wall climbing found in {root}')
            if isinstance(node.get('power'), str): pending.append(node['power'])

# Selkies use Minecraft's air supply and underwater HUD.
traits = powers['andromeda_origins:selkie/aquatic_traits']
check(not any(node.get('type') == 'apoli:water_breathing' for node in walk(traits)),
      'Selkie aquatic traits must not override the air supply')
for path, origin in origins:
    if path.stem in ('selkie', 'champion_selkie'):
        check('andromeda_origins:selkie/aquatic_traits' in origin['powers'],
              f'{path.name}: shared aquatic traits missing')

# Lichling shares the same primary across standard and Champion Origins. Downed state
# must win over sneak targeting, or the cooldown can be consumed without self-revival.
lichling=powers['andromeda_origins:lichling/primary']
first=lichling['primary']['entity_action']['actions'][0]['condition']
check(first.get('type')=='origins:or' and
      first.get('conditions',[{}])[0].get('type')=='andromeda_origins:incapacitated',
      'Lichling self-revival must take priority while incapacitated')
for path,origin in origins:
    if path.stem in ('lichling','champion_lichling'):
        check('andromeda_origins:lichling/primary' in origin['powers'],
              f'{path.name}: shared self-revival power is missing')
sounds=data.get(RES/'assets/andromeda_origins/sounds.json',{})
referenced=set()
for definition in sounds.values():
    for entry in definition['sounds']:
        name=entry if isinstance(entry,str) else entry['name']
        namespace,name=name.split(':',1) if ':' in name else ('andromeda_origins',name)
        if namespace=='andromeda_origins':referenced.add(name+'.ogg')
actual={p.relative_to(RES/'assets/andromeda_origins/sounds').as_posix() for p in (RES/'assets/andromeda_origins/sounds').rglob('*.ogg')}
check(referenced==actual,f'Sound registry/files mismatch: missing={referenced-actual}, unregistered={actual-referenced}')
for cfg in (ROOT/'src/main').glob('*.mixins.json'):
    definition=json.loads(cfg.read_text())
    for name in definition.get('mixins',[])+definition.get('client',[]):
        package=definition['package']+'.'+name
        check((ROOT/'src/main/kotlin'/Path(package.replace('.','/')+'.kt')).exists(),f'Missing Kotlin Mixin {package}')
check(not list((ROOT/'src').rglob('*.java')),'Java sources remain in Kotlin project')
badge_dir=RES/'assets/andromeda_origins/textures/gui/badge'
check({p.relative_to(badge_dir).as_posix() for p in badge_dir.rglob('*.png')}=={'fallback.png'},'Unexpected copied badge assets or missing original fallback')
if (badge_dir/'fallback.png').exists():
    import struct
    check(struct.unpack('>II',(badge_dir/'fallback.png').read_bytes()[16:24])==(9,9),'Incorrect fallback badge dimensions')
for path in (ROOT/'src/main/kotlin/andromeda/origins/mixin').rglob('*.kt'):
    check('companion object' not in path.read_text(),f'Unsafe singleton scaffold in {path.name}')
    if '@JvmStatic' in path.read_text() and re.search(r'\bobject\s+\w+', path.read_text()):
        compiled = path.relative_to(ROOT/'src/main/kotlin').with_suffix('.class').as_posix()
        check('"'+compiled+'"' in (ROOT/'build.gradle.kts').read_text(), f'Static Mixin missing bytecode sanitation: {path.name}')
spheres=data.get(RES/'assets/andromeda_origins/particle_spheres.json',{})
check(set(spheres)=={'soul','water'},'Particle sphere presets missing')
for name,points in spheres.items():check(len(points)==200 and all(len(p)==3 for p in points),f'{name}: incorrect sphere geometry')
# Git normalizes JSON to LF; local Windows edits may still use CRLF.
# Preserve exact JSON content hashes except checkout line endings; keep binary hashes exact.
manifest=json.loads((ROOT/'tools/selkie-baseline.json').read_text())
for name,digest in manifest.items():
    path=ROOT/name
    check(path.exists() and hashlib.sha256(path.read_bytes().replace(b'\r\n', b'\n') if path.suffix == '.json' else path.read_bytes()).hexdigest()==digest,f'Selkie data changed: {name}')
for name in ('big_sphere','big_sphere2','web_nest','fireball','dragon_charge'):
    check(not list((RES/'data/andromeda_origins/function').rglob(name+'.mcfunction')),f'Retired helper remains: {name}')
# Explicit custom HUD textures must be bundled; upstream community artwork is not a stable dependency.
for path, definition in data.items():
    if not path.is_relative_to(powers_dir): continue
    for node in walk(definition):
        hud = node.get('hud_render') if isinstance(node, dict) else None
        if not isinstance(hud, dict) or 'sprite_location' not in hud: continue
        texture = hud['sprite_location']
        namespace, texture_path = texture.split(':', 1) if ':' in texture else ('minecraft', texture)
        check(namespace == 'andromeda_origins', f'{path.relative_to(RES)}: HUD texture must be bundled: {texture}')
        check((RES/'assets'/namespace/texture_path).is_file(), f'{path.relative_to(RES)}: missing HUD texture {texture}')

# Every visible custom HUD and explicit tooltip badge has a resolvable fallback.
for path, definition in data.items():
    for node in walk(definition):
        if not isinstance(node, dict): continue
        hud = node.get('hud_render')
        if isinstance(hud, dict) and hud.get('should_render', True) and 'sprite_location' in hud:
            fallback = hud.get('fallback')
            check(isinstance(fallback, dict) and fallback.get('sprite_location') == 'apoli:textures/gui/resource_bar.png'
                  and fallback.get('bar_index') == 0 and fallback.get('icon_index') == 0,
                  f'{path.relative_to(RES)}: missing safe native HUD fallback')
        if node.get('type') in ('origins:tooltip', 'apoli:tooltip') and 'sprite' in node:
            check(node.get('fallback') == 'andromeda_origins:textures/gui/badge/fallback.png',
                  f'{path.relative_to(RES)}: missing bundled badge fallback')

# Both loaders register the same controls before Apoli receives session data.
bindings = RES/'data/andromeda_origins/keybinds'
labels = data.get(RES/'assets/andromeda_origins/lang/en_us.json', {})
client = (ROOT/'src/main/kotlin/andromeda/origins/client/AndromedaOriginsClient.kt').read_text(encoding='utf-8')
registered = re.findall(r'bind\("([a-z_]+)"', client)
check(sorted(registered) == sorted(p.stem for p in bindings.glob('*.json')),
      'Client key registrations must match the packaged bindings exactly once')
for path in bindings.glob('*.json'):
    binding = data.get(path, {})
    category = binding.get('category')
    check(category == 'category.andromeda_origins' and labels.get(category),
          f'Missing or inconsistent Controls category for {path.stem}')
    default = 'key.keyboard.c' if path.stem == 'toggle' else 'key.keyboard.unknown'
    check(binding.get('key') == default, f'Unexpected default key for {path.stem}')
    check(labels.get('key.andromeda_origins.' + path.stem) == data.get(path, {}).get('name'),
          f'Missing or inconsistent key label for {path.stem}')
for path in (RES/'data/andromeda_origins/tags/item/food/compat').glob('*.json'):
    entries = data.get(path, {}).get('values', [])
    check(entries and all(isinstance(v, dict) and v.get('required') is False for v in entries),
          f'{path.name} must use optional item IDs')

# Direct overlay textures must resolve to packaged files, not shorthand sprite IDs.
for path, definition in data.items():
    for node in walk(definition):
        if isinstance(node, dict) and node.get('type') in ('origins:overlay', 'apoli:overlay'):
            texture = node.get('texture', '')
            if texture.startswith('andromeda_origins:'):
                check((RES/'assets/andromeda_origins'/texture.split(':',1)[1]).is_file(), f'Missing overlay texture {texture} in {path}')
if errors:
    print('\n'.join(errors),file=sys.stderr)
    sys.exit(1)
print(f'Validated {len(data)} JSON files, {len(powers)} powers, {len(origins)} Origins, {len(actual)} sounds, and {len(manifest)} preserved Selkie baselines.')
