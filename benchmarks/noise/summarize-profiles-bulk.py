from pathlib import Path
from collections import Counter
import json
base=Path('/tmp/c114-evidence/bulk');summary={}
for label in ['original','fork','plain']:
 events=json.loads((base/f'profile-{label}.json').read_text())['recording']['events']
 groups=Counter();tops=Counter();allocs=Counter();objects=Counter();traces={}
 for event in events:
  v=event['values']; stack=v.get('stackTrace') or {};frames=stack.get('frames',[])
  methods=[x['method']['type']['name']+'.'+x['method']['name'] for x in frames]
  if event['type']=='jdk.ExecutionSample':
   top=methods[0] if methods else '(no stack)';tops[top]+=1
   # Exclusive categories: each sample belongs to its deepest matching operation.
   if any('com/southernstorm/noise/crypto/' in m or 'com/southernstorm/noise/protocol/ChaChaPolyCipherState' in m for m in methods):group='portable cipher'
   elif any(('com/sun/crypto/provider/' in m and any(x in m for x in ['ChaCha','Poly1305'])) or 'sun/security/util/math/intpoly/' in m for m in methods):group='JDK cipher/math'
   elif any('TransportMeasurement' in m and 'channelRead0' in m for m in methods):group='benchmark byte validation'
   elif any('NoiseXXCodec' in m for m in methods):group='other Noise codec (including copies)'
   elif any('YamuxFrameCodec' in m for m in methods):group='Yamux frame codec (including copies)'
   else:group='other'
   groups[group]+=1
  elif event['type']=='jdk.ObjectAllocationSample':
   weight=v['weight']; obj=v['objectClass']['name'];objects[obj]+=weight
   group='Noise codec' if any('NoiseXXCodec' in m for m in methods) else 'JDK cipher' if any('com/sun/crypto/provider/' in m for m in methods) else 'other'
   allocs[group]+=weight
   if group=='Noise codec' and group not in traces: traces[group]=methods
 total=sum(groups.values())
 summary[label]={'execution_samples':total,'exclusive_groups':{k:{'count':v,'percent':round(v/total*100,2)} for k,v in groups.items()},'leading_frames':tops.most_common(15),'allocation_sample_weights':dict(allocs),'sampled_object_weights':objects.most_common(6),'example_noise_allocation':traces.get('Noise codec')}
(base/'profile-summary.json').write_text(json.dumps(summary,indent=2))
for label,s in summary.items(): print(label,json.dumps({k:v for k,v in s.items() if k not in ['example_noise_allocation']},indent=2))
