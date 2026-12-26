"""Write the disposable flat fixture at y=0 and the QA display settings."""
import gzip
import struct


def create(game, saves, pair):
    saves.mkdir(exist_ok=True,parents=True)
    def st(s):
     b=s.encode();return struct.pack('>H',len(b))+b
    def tag(v):
     if isinstance(v,bool):return 1,bytes([int(v)])
     if isinstance(v,str):return 8,st(v)
     if isinstance(v,int):return 3,struct.pack('>i',v)
     if isinstance(v,tuple): return 4,struct.pack('>q',v[0])
     if isinstance(v,list):
      ps=[tag(t) for t in v];return 9,bytes([ps[0][0] if ps else 0])+struct.pack('>i',len(v))+b''.join(t[1] for t in ps)
     if isinstance(v,dict):return 10,b''.join(bytes([i])+st(k)+b for k,val in v.items() for i,b in [tag(val)])+b'\0'
    def normal(id,preset):return dict(type='minecraft:'+id,generator=dict(type='minecraft:noise',settings='minecraft:'+preset,biome_source=dict(type='minecraft:multi_noise',preset='minecraft:'+preset)))
    dims={'minecraft:overworld':dict(type='minecraft:overworld',generator=dict(type='minecraft:flat',settings=dict(biome='minecraft:plains',lakes=False,features=False,layers=[dict(block='minecraft:'+b,height=h) for b,h in [('bedrock',1),('stone',59),('dirt',3),('grass_block',1)]]))),'minecraft:the_nether':normal('the_nether','nether'),'minecraft:the_end':dict(type='minecraft:the_end',generator=dict(type='minecraft:noise',settings='minecraft:end',biome_source=dict(type='minecraft:the_end')))}
    data=dict(DragonFight={},DataVersion=3465,Version=dict(Id=3465,Name='1.20.1',Series='main',Snapshot=False),LevelName='RF2 isolated QA',GameType=0 if pair else 1,initialized=True,allowCommands=True,SpawnX=0,SpawnZ=0,SpawnY=0,DayTime=(3400,),Time=(3400,),GameRules=dict(doPatrolSpawning='false',doTraderSpawning='false',sendCommandFeedback='false',doMobLoot='false',mobGriefing='false',doMobSpawning='false',doDaylightCycle='false',doWeatherCycle='false'),DataPacks=dict(Enabled=['vanilla','mod:forge'],Disabled=[]),WorldGenSettings=dict(seed=(0,),generate_features=False,bonus_chest=False,dimensions=dims))
    if not (saves/'level.dat').exists():
     (saves/'level.dat').write_bytes(gzip.compress(b'\n\0\0'+tag({'Data':data})[1]))
    (game/'options.txt').write_text('version:3465\nlang:zh_cn\nrenderDistance:5\nsimulationDistance:5\nentityDistanceScaling:2.0\nmaxFps:60\nshowAutosaveIndicator:false\noperatorItemsTab:false\nclouds:false\nrenderClouds:false\nentityShadows:true\nparticles:0\nrawMouseInput:false\nattackIndicator:0\npauseOnLostFocus:false\nsoundCategory_master:0.0\nsoundCategory_music:0.0\nguiScale:3\nonboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\nenableVsync:false\n')
