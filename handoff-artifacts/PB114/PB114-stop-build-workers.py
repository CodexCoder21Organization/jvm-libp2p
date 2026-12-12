from pathlib import Path
import os,signal,time,json
prefix=b'/tmp/claude-1000/-code/47ca6374-a5ad-40b3-9829-aa2f29db2aaa/scratchpad/lanes/out/PB114-jdk11/bin/java'
owned=[]
for p in Path('/proc').iterdir():
 if not p.name.isdigit():continue
 try:cmd=(p/'cmdline').read_bytes()
 except OSError:continue
 if cmd.split(b'\0',1)[0]==prefix:owned.append(int(p.name))
for pid in owned:
 try:os.kill(pid,signal.SIGTERM)
 except ProcessLookupError:pass
def live(pid):
 try:return Path(f'/proc/{pid}/stat').read_text().split()[2]!='Z'
 except FileNotFoundError:return False
until=time.monotonic()+5
while any(live(p)for p in owned)and time.monotonic()<until:time.sleep(.1)
for pid in owned:
 if live(pid):
  try:os.kill(pid,signal.SIGKILL)
  except ProcessLookupError:pass
print('Stopped owned JDK11 build processes:',owned)
