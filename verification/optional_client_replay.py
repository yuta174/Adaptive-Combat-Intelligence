from pathlib import Path
import ctypes as C, ctypes.util, hashlib, json, os, re, secrets, subprocess as sp, sys, time, uuid
root=Path.cwd()
qa=root/'aci-coop'
server=qa/'server'
client=root/'aci-client'
display=root/'aci-display'

def logtext(p): return p.read_text(errors='replace') if p.exists() else ''
def wait(p,check,*,proc=None,timeout=100,tag='verification'):
 end=time.monotonic()+timeout
 while time.monotonic()<end:
  text=logtext(p)
  if check(text): return text
  if proc and proc.poll() is not None: raise RuntimeError(tag+' failed, exit '+str(proc.returncode)+'\n'+'\n'.join(text.splitlines()[-18:]))
  time.sleep(.4)
 raise RuntimeError(tag+' timed out\n'+'\n'.join(logtext(p).splitlines()[-14:]))
def focus_and_type(env, word, choose=False):
 x=C.CDLL('libX11.so.6'); t=C.CDLL('libXtst.so.6')
 U=C.c_ulong; D=C.c_void_p
 for f,arg,rest in [
   ('XOpenDisplay',[C.c_char_p],D),('XDefaultRootWindow',[D],U),
   ('XQueryTree',[D,U,C.POINTER(U),C.POINTER(U),C.POINTER(C.POINTER(U)),C.POINTER(C.c_uint)],C.c_int),
   ('XFetchName',[D,U,C.POINTER(C.c_char_p)],C.c_int),
   ('XSetInputFocus',[D,U,C.c_int,U],C.c_int),('XStringToKeysym',[C.c_char_p],U),
   ('XKeysymToKeycode',[D,U],C.c_ubyte),('XFlush',[D],C.c_int),('XCloseDisplay',[D],C.c_int)]:
  getattr(x,f).argtypes=arg;getattr(x,f).restype=rest
 t.XTestFakeKeyEvent.argtypes=[D,C.c_uint,C.c_int,U]
 t.XTestFakeMotionEvent.argtypes=[D,C.c_int,C.c_int,C.c_int,U]
 t.XTestFakeButtonEvent.argtypes=[D,C.c_uint,C.c_int,U]
 os.environ['XAUTHORITY']=env['XAUTHORITY']
 conn=x.XOpenDisplay(env['DISPLAY'].encode())
 if not conn: raise RuntimeError('Could not open X test display')
 r,p,k,n=U(),U(),C.POINTER(U)(),C.c_uint()
 try:
  x.XQueryTree(conn,x.XDefaultRootWindow(conn),C.byref(r),C.byref(p),C.byref(k),C.byref(n))
  chosen=None
  for i in range(n.value):
   title=C.c_char_p()
   if x.XFetchName(conn,k[i],C.byref(title)) and title.value and b'Minecraft' in title.value:
    chosen=k[i]; print('Client window:',title.value.decode(errors='replace'),flush=True)
  if chosen is None:raise RuntimeError('Minecraft window not found')
  x.XSetInputFocus(conn,chosen,2,0);x.XFlush(conn);time.sleep(.35)
  def send(key,hold=.08):
   code=x.XKeysymToKeycode(conn,x.XStringToKeysym(key.encode()))
   assert code
   t.XTestFakeKeyEvent(conn,code,1,0);x.XFlush(conn);time.sleep(hold)
   t.XTestFakeKeyEvent(conn,code,0,0);x.XFlush(conn);time.sleep(.07)
  if choose:
   # Tensura's first-join race screen is reported on the rendered client.
   t.XTestFakeMotionEvent(conn,0,411,461,0);x.XFlush(conn);time.sleep(.2)
   t.XTestFakeButtonEvent(conn,1,1,0);x.XFlush(conn);time.sleep(.1)
   t.XTestFakeButtonEvent(conn,1,0,0);x.XFlush(conn);return
  send('w',1.15);send('space',.2)
  send('t');time.sleep(.4)
  for key in word:send(key if key!=' ' else 'space',.025)
  send('Return')
 finally:x.XCloseDisplay(conn)
def down(p):
 if not p or p.poll() is not None:return
 p.terminate()
 try:p.wait(8)
 except sp.TimeoutExpired:p.kill();p.wait()
def send(p,command):
 p.stdin.write(command+'\n');p.stdin.flush()
cfg=json.loads((client/'launch-config.json').read_text())
one='ACICoopOne'; two='ACICoopTwo'
dirs={one:qa/'client-one',two:qa/'client-two'}
dnums={one:99,two:100}
ds=None
xservers={}
clients={}
sm=server/'server.log'
proof=qa/'proof.txt'
spell='tensura:fire_aspectual'
selector='@e[type=minecraft:zombie,tag=aci_coop_mob,limit=1]'
def say(message):
    print(message,flush=True)
    with proof.open('a') as f:f.write(message+'\n')
def uid(name):
    return uuid.UUID(bytes=hashlib.md5(('OfflinePlayer:'+name).encode()).digest(),version=3)
def start_display(name):
    n=dnums[name]; auth=dirs[name]/'display-auth'
    auth.touch(mode=0o600,exist_ok=True)
    sp.run(['xauth','-f',str(auth),'add',f'127.0.0.1:{n}','MIT-MAGIC-COOKIE-1',secrets.token_hex(16)],check=True)
    envi=dict(os.environ,DISPLAY=f'127.0.0.1:{n}.0',XAUTHORITY=str(auth),LIBGL_ALWAYS_SOFTWARE='1',LP_NUM_THREADS='2',ALSOFT_DRIVERS='null',MESA_SHADER_CACHE_DIR=str(dirs[name]/'shader-cache'))
    with (dirs[name]/'display.log').open('w') as out:
        xservers[name]=sp.Popen([str(display/'Xvfb'),f':{n}','-screen','0','1024x640x24','-noreset','-listen','tcp','-nolisten','local','-nolisten','unix','-auth',str(auth)],stdout=out,stderr=sp.STDOUT,env=envi)
    for _ in range(30):
        if sp.run(['xset','q'],env=envi,stdout=sp.DEVNULL,stderr=sp.DEVNULL).returncode==0:return envi
        if xservers[name].poll() is not None:raise RuntimeError(logtext(dirs[name]/'display.log'))
        time.sleep(.25)
    raise RuntimeError('Display did not answer: '+name)
def launch(name, env, suffix):
    game=dirs[name]; path=game/f'{suffix}.log'
    args=['java','-Xmx2200M','-XX:ActiveProcessorCount=2',*cfg['jvm'],cfg['main'],'--username',name,
          '--version','neoforge-21.1.262','--gameDir',str(game),'--assetsDir',str(client/'assets'),
          '--assetIndex',cfg['assetIndex'],'--uuid',str(uid(name)).replace('-',''),'--accessToken','0',
          '--userType','legacy','--versionType','release','--width','880','--height','540',
          '--quickPlayPath',str(game/'quickplay'/'log.json'),'--quickPlayMultiplayer','127.0.0.1:25568',*cfg['neo']]
    with path.open('w') as out:clients[name]=sp.Popen(args,cwd=game,stdout=out,stderr=sp.STDOUT,env=env)
    return path
def snapshot():
    return len(logtext(sm))
def tail(n):
    return logtext(sm)[n:]
def expect_server(check,tag,seconds=25,proc=None,offset=0):
    return wait(sm,lambda s:check(s[offset:]),proc=proc or ds,timeout=seconds,tag=tag)[offset:]
def action(command):
    send(ds,command)
def ensure_players(count, names):
    pos=snapshot(); action('list')
    out=expect_server(lambda s:re.search(rf'There are {count} of a max of \d+ players online:',s) is not None,'online player count',offset=pos)
    assert any(all(n in ln for n in names) and f'There are {count} of a max of' in ln for ln in out.splitlines()),out
    return next(ln.split(']: ',1)[-1] for ln in out.splitlines() if f'There are {count} of a max of' in ln)
def play(name,env,word,choose=False):
    if choose:
        sp.run(['import','-window','root',str(dirs[name]/'race-before.png')],env=env,timeout=6,check=False,stdout=sp.DEVNULL,stderr=sp.DEVNULL)
        focus_and_type(env,None,choose=True)
        time.sleep(2)
        sp.run(['import','-window','root',str(dirs[name]/'race-after.png')],env=env,timeout=6,check=False,stdout=sp.DEVNULL,stderr=sp.DEVNULL)
    action(f'tp {name} {0 if name==one else 22} 101 0 0 0')
    time.sleep(1)
    pos=snapshot(); action(f'data get entity {name} Pos')
    expect_server(lambda s:f'{name} has the following entity data: [' in s,name+' before movement',offset=pos)
    focus_and_type(env,word)
    expect_server(lambda s:f'<{name}> {word}' in s,name+' keyboard chat',proc=clients[name],offset=pos)
    action(f'data get entity {name} Pos')
    out=expect_server(lambda s:s.count(f'{name} has the following entity data: [')>=2,name+' after movement',offset=pos)
    coords=re.findall(re.escape(name)+r' has the following entity data: (\[[^\n]+\])',out)
    assert len(coords)>=2 and coords[-1]!=coords[0],out
    say(f'{name}: client movement and chat verified {coords[0]} -> {coords[-1]}')
def target_state(name,second_x):
    far=two if name==one else one
    action(f'tp {far} {second_x} 101 0 0 0')
    action(f'tp {name} 0 101 0 0 0')
    action(f'attribute {name} minecraft:generic.max_health base set 280')
    action(f'effect give {name} minecraft:instant_health 1 8 true')
    time.sleep(1)
def saved_score(name):
    mem_pattern=rf'Saved {uid(name)}\|{spell}/mode/0 = ([-\d.]+)'
    since=snapshot()
    action(f'aci memory {selector}')
    time.sleep(.6)
    scores=re.findall(mem_pattern,tail(since))
    return float(scores[-1]) if scores else None
def wait_score(name,seconds=35):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        score=saved_score(name)
        if score is not None and score>0:return score
        time.sleep(1.1)
    raise RuntimeError(f'No positive ACI score stored for {name} (scores in server log)')
def sample(t):
    listing=ensure_players(2,[one,two])
    p=snapshot()
    action('tick query')
    action('aci stats')
    out=expect_server(lambda s:'ACI last ' in s,'timing sample',offset=p)
    lines=[ln.split(']: ',1)[-1] for ln in out.splitlines()
           if 'ACI last ' in ln or 'milliseconds per tick' in ln or 'Target tick rate' in ln or 'tick rate' in ln or 'per tick' in ln]
    say(f'Coop sample t={t}: {listing}')
    for ln in lines:say('  '+ln)
qa=root/'aci-22-client';server=qa/'server';sm=server/'server.log';proof=qa/'proof.txt'
one='ACICannonQA';dirs={one:qa/'player'};dnums={one:109}
spell='trnightmare:steel_make_cannon'
try:
    proof.write_text('')
    env=start_display(one)
    with sm.open('w') as out:
        ds=sp.Popen(['java','-Xmx2300M','-XX:ActiveProcessorCount=3','@libraries/net/neoforged/neoforge/21.1.262/unix_args.txt','--nogui'],cwd=server,stdin=sp.PIPE,stdout=out,stderr=sp.STDOUT,text=True)
    wait(sm,lambda s:'For help, type "help"' in s,proc=ds,timeout=100)
    action('gamerule doMobSpawning false')
    action('gamerule doDaylightCycle false')
    action('time set midnight')
    action('difficulty normal')
    action('forceload add -16 -16 15 15')
    cl=launch(one,env,'first')
    expect_server(lambda s:f'{one} joined the game' in s,'Real client joined',seconds=145,proc=clients[one])
    assert "Adaptive Combat Intelligence 0.1.22-dev (tensura_aci)" not in logtext(cl)
    say('Real NeoForge client without ACI joined the 0.1.22-dev dedicated server.')
    action('fill -9 100 -10 9 100 12 minecraft:stone')
    time.sleep(7)
    focus_and_type(env,None,choose=True)
    time.sleep(2)
    play(one,env,'cannon trial ready')
    action(f'tp {one} 0 101 0 0 0')
    action(f'attribute {one} minecraft:generic.max_health base set 240')
    action(f'effect give {one} minecraft:instant_health 1 8 true')
    time.sleep(1)
    action('summon minecraft:zombie 0 101 7 {Tags:["aci_coop_mob"],PersistenceRequired:1b,NoAI:1b,Rotation:[180f,0f]}')
    action(f'attribute {selector} minecraft:generic.movement_speed base set 0')
    action(f'attribute {selector} tensura:max_magicule base set 1000000')
    action(f'tensura edit stat {selector} magicule current set max')
    action(f'tensura edit ability grant {selector} {spell}')
    action(f'tensura edit ability mastery {selector} {spell} max')
    action(f'data merge entity {selector} {{NoAI:0b}}')
    n=wait_score(one,35)
    say(f'Steel Make Cannon armed, auto-fired and damaged the connected client; saved mode-zero score {n}.')
    action('stop');ds.wait(45)
    assert ds.returncode==0 and 'All dimensions are saved' in logtext(sm)
    say('COVERAGE-CLIENT-PASS')
finally:
    for c in clients.values():down(c)
    if ds and ds.poll() is None:
        try:action('stop');ds.wait(15)
        except (BrokenPipeError,sp.TimeoutExpired):pass
    down(ds)
    for x in xservers.values():down(x)
