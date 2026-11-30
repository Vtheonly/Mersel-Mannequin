package com.mersel.mannequin

import kotlin.math.*

enum class Lesson(val label:String,val az:Double) {
    FRONT("Front • center line",0.0), SIDE("Side • balance planes",-PI/2),
    BACK("Back • matching lines",PI), PATTERN("Paper ↔ mannequin",0.0),
    GARMENT("Karakou • garment preview",0.0)
}
data class BandState(val tilt:Float=0f,val gap:Float=0f,val raise:Float=0f,val visible:Boolean=true):java.io.Serializable {
    fun coordinates(level:Int,half:Int,u:Double)=Form.band(level,half,u,
        tilt.toDouble(),gap.toDouble(),.08*raise.toDouble())
    fun center(level:Int,half:Int,u:Double):V {
        val (y,t)=coordinates(level,half,u)
        return Form.surface(y,t,.009)
    }
    fun mesh(level:Int,half:Int,highlighted:Boolean=false):Mesh =
        tube(80,if(highlighted) .008 else .005){u->center(level,half,u)}
    fun sideAnchor(level:Int):Pair<Double,Double> {
        val g=.035*gap
        return coordinates(level,1,(PI/2-g)/(PI-g))
    }
}
data class StudioState(
    val lesson:Lesson=Lesson.FRONT,
    val bands:List<BandState> = List(4){BandState()},
    val selected:Int=1,
    val reference:Boolean=false,
    val compare:Boolean=false,
    val panel:Int=0,
    val pieceProgress:Map<Int,Float> = emptyMap(),
    val showSet:Boolean=true,
    val boardOnly:Boolean=false,
    val selectedMarks:Map<Int,String> = emptyMap()
):java.io.Serializable {
    val unfold get()=pieceProgress[panel]?:0f
    val selectedMark get()=selectedMarks[panel]
    fun withMark(id:String?)=copy(selectedMarks=if(id==null)selectedMarks-panel else selectedMarks+(panel to id))
    init { require(bands.size==4 && selected in 0..3 && panel in panels.indices && pieceProgress.all{it.key in panels.indices && it.value in 0f..1f}) }
    fun withUnfold(value:Float)=copy(pieceProgress=pieceProgress+(panel to value),boardOnly=boardOnly&&value==1f)
    fun visiblePieces()=panels.indices.filter{it==panel || (showSet && panels[it].set==panels[panel].set)}
    fun unfoldSet(value:Float)=copy(pieceProgress=pieceProgress+visiblePieces().associateWith{value},boardOnly=boardOnly&&value==1f)
    fun edit(f:(BandState)->BandState)=copy(bands=bands.mapIndexed { i,b -> if(i==selected) f(b) else b })
    fun correct()=copy(bands=List(4){BandState()})
    fun incorrect()=copy(bands=List(4){if(lesson==Lesson.BACK) BandState(gap=1f) else BandState(tilt=1f)})
}
enum class SurfaceColor(val rgba:FloatArray,val unlit:Boolean=false,val metallic:Float=0f,val rough:Float=.85f) {
    LINEN(floatArrayOf(.91f,.79f,.62f,1f),rough=.94f), WOOD(floatArrayOf(.55f,.29f,.11f,1f),rough=.58f),
    STEEL(floatArrayOf(.48f,.51f,.53f,1f),metallic=.18f,rough=.42f),
    RED(floatArrayOf(.67f,.017f,.023f,1f),true),
    DARK(floatArrayOf(.027f,.024f,.022f,1f),true),
    PAPER(floatArrayOf(.83f,.93f,.96f,1f),true,rough=.92f),
    PAPER_ALT(floatArrayOf(.98f,.89f,.72f,1f),true,rough=.92f),
    PAPER_EDGE(floatArrayOf(.13f,.23f,.19f,1f),true),
    GRAIN(floatArrayOf(.22f,.12f,.52f,1f),true),
    SELECT(floatArrayOf(.95f,.47f,.035f,1f),true),
    PIECE_SELECT(floatArrayOf(.02f,.37f,.31f,1f),true),
    VELVET(floatArrayOf(.23f,.024f,.055f,1f),rough=.84f),
    GOLD_THREAD(floatArrayOf(.98f,.66f,.22f,1f),metallic=.22f,rough=.43f)
}
data class Part(val name:String,val mesh:Mesh,val color:SurfaceColor,val morphs:List<Mesh> = emptyList(),
    val uv:List<Pair<Double,Double>>?=null)
object SceneModel {
    private fun staticParts():List<Part> {
        val wood=listOf(.888 to .001,.888 to .13,.907 to .153,.932 to .147,.945 to .10,.965 to .075,.995 to .071,1.013 to .082,1.035 to .082,1.052 to .06,1.15 to .09,1.19 to .091,1.205 to .065,1.21 to .001)
        val steel=listOf(-1.48 to .001,-1.48 to .28,-1.465 to .29,-1.44 to .28,-1.44 to .034,-.82 to .034,-.81 to .055,-.78 to .055,-.78 to .001)
        return listOf(Part("body",torso(),SurfaceColor.LINEN),Part("wood",lathe(wood,.018),SurfaceColor.WOOD),Part("stand",lathe(steel),SurfaceColor.STEEL),
            Part("bottom-cap",torsoCap(Form.low,false),SurfaceColor.LINEN),Part("top-cap",torsoCap(Form.high,true),SurfaceColor.LINEN))
    }
    private fun line(name:String,color:SurfaceColor=SurfaceColor.RED,r:Double=.005,path:(Double)->V)=Part(name,tube(72,r,path),color)
    private fun bandParts(i:Int,h:Int,selected:Boolean):Part =
        Part((if(selected) "selected-" else "band-")+i+"-"+h,
            BandState().mesh(i,h,selected),if(selected) SurfaceColor.SELECT else SurfaceColor.RED)
    private fun references():List<Part> {
        val out=mutableListOf<Part>()
        val side=-PI/2
        out+=line("neck"){u->Form.surface(Form.neck,u*2*PI)}
        out+=line("front-center"){u->Form.surface(Form.low+.009+(Form.neck-Form.low-.009)*u,0.0)}
        out+=line("back-center"){u->Form.surface(Form.low+.009+(Form.neck-Form.low-.009)*u,PI)}
        out+=line("princess"){u->val y=Form.low+.009+(.625-Form.low-.009)*u;Form.surface(y,Form.princess(y))}
        out+=line("side-center"){u->Form.surface(Form.low+.009+(.625-Form.low-.009)*u,side)}
        out+=line("side-shoulder"){u->Form.surface(.605+.137*u,side+.02-.16*u)}
        val pinPositions=listOf(Form.neck to (side-.14),.605 to (side+.02),-.02 to side,-.48 to side)
        pinPositions.forEachIndexed { i,(y,t)->
            val (tip,head)=Form.pin(y,t)
            out+=Part("pin-"+i+"-shaft",tube(12,.0028){u->tip.mix(head,u)},SurfaceColor.STEEL)
            out+=Part("pin-"+i+"-head",sphere(head,.011),SurfaceColor.DARK)
        }
        Form.levels.forEachIndexed { i,y->
            out+=line("corner-"+i+"-a",SurfaceColor.DARK,.0027){u->Form.surface(y+.065*u,side+.13,.012)}
            out+=line("corner-"+i+"-b",SurfaceColor.DARK,.0027){u->Form.surface(y+.065,side+.13*(1-u),.012)}
        }
        listOf(0,1,3).forEach { i->for(k in 0..1) {
            out+=line("equal-"+i+"-"+k,r=.0037){u->Form.surface(Form.levels[i]-.035+.07*u,PI+.13+.045*k,.015)}
        }}
        // Surface-tracked circled numerals; strokes follow the same torso parameterization.
        val digits=listOf(listOf(0 to 1),listOf(0 to 2,2 to 3,3 to 4,4 to 5,5 to 6),
            listOf(0 to 2,2 to 3,3 to 4,4 to 2,4 to 6),listOf(0 to 4,4 to 3,2 to 6))
        val points=listOf(-.5 to .7,-.15 to -.7,.5 to .7,.5 to .0,-.5 to .0,-.5 to -.7,.5 to -.7)
        listOf(.56 to (PI+.73),-.13 to (PI+.36),-.56 to (PI+.75),-.72 to (PI+.75)).forEachIndexed { i,(y,t)->
            out+=line("badge-"+i+"-ring",SurfaceColor.DARK,.0026){u->Form.surface(y+.036*sin(2*PI*u),t+.08*cos(2*PI*u),.015)}
            digits[i].forEachIndexed { j,(a,b)->out+=line("badge-"+i+"-"+j,SurfaceColor.DARK,.0026){u->
                val x=points[a].first*(1-u)+points[b].first*u;val h=points[a].second*(1-u)+points[b].second*u
                Form.surface(y+h*.033,t+x*.085,.017)
            }}
        }
        return out
    }
    // One authoritative mesh function for the asset and CPU animation.
    fun panelMesh(panel:Panel,suffix:String,progress:Double):Mesh {
        if(suffix.isEmpty())return panel.meshAt(progress)
        val highlight=suffix.startsWith("selection-")
        val id=suffix.removePrefix("selection-")
        val path=panel.marks().first{it.first==id}.second
        return tube(36,if(highlight).0045 else .0026){t->
            val(u,v)=path(t)
            panel.markPoint(u,v,progress)
        }
    }
    fun all():List<Part> {
        val out=staticParts().toMutableList()
        out+=references()
        out+=Karakou.parts()
        for(i in 0..3) for(h in 0..1){out+=bandParts(i,h,false);out+=bandParts(i,h,true)}
        panels.forEachIndexed { index,panel->
            val a=panelMesh(panel,"",0.0)
            val color=if(panels.take(index).count{it.set==panel.set}%2==0) SurfaceColor.PAPER else SurfaceColor.PAPER_ALT
            out+=Part("panel-"+panel.id,a,color)
            panel.marks().forEach { (id,_)->
                val ink=if(id.startsWith("edge")||id.startsWith("notch")) SurfaceColor.PAPER_EDGE else if(id.startsWith("grain")) SurfaceColor.GRAIN else SurfaceColor.RED
                out+=Part("panel-"+panel.id+"-"+id,panelMesh(panel,id,0.0),ink)
                if(id.startsWith("edge")) {
                    out+=Part("panel-"+panel.id+"-selection-"+id,panelMesh(panel,"selection-"+id,0.0),SurfaceColor.PIECE_SELECT)
                }
            }
        }
        return out
    }
}
