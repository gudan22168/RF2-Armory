"""Rebuild six firearms, seven throwables and the first refits.

Run with Python 3.11 from any directory. Sources in the other eight weapon
packs are inputs. Native TaCZ animation data lives outside Blockbench files.
Without --sounds the checked-in OGGs are preserved verbatim.
"""
from argparse import ArgumentParser
import field_audio
import field_models
import field_pack
import field_satchel
import field_balance
import field_throwables
import field_tracks
from field_rig import IDS

MAKERS=(field_models.assault,field_models.smg,field_models.sniper,
        field_models.heavy,field_models.nano,field_models.wasp)

def main():
    parser=ArgumentParser(description=__doc__)
    parser.add_argument('--sounds',action='store_true',help='Regenerate the synthesized weapon and field cues')
    parser.add_argument('--data-only',action='store_true',
                        help='Preserve exported models, textures and icons')
    args=parser.parse_args()
    for i,make in enumerate(MAKERS):
        if not args.data_only:
            model=make(True)
            if model.key!=IDS[i]:
                raise ValueError('Model order and data order disagree')
            model.export()
        field_pack.export(i)
        field_tracks.build(i,True)
    field_pack.common()
    field_balance.build()
    if not args.data_only:
        field_satchel.build(True)
        import field_refit
        field_refit.build()
        import field_station
        field_station.build()
    if args.sounds:
        import field_foley
        field_foley.build()
    field_throwables.build(data=args.data_only)
    field_audio.apply()
    if args.sounds:
        field_audio.effects()
    if not args.data_only:
        import field_sights
        field_sights.build()
    import field_refit_lang
    field_refit_lang.build()

if __name__=='__main__':
    main()
