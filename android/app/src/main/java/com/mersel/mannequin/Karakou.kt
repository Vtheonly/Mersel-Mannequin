package com.mersel.mannequin

import kotlin.math.*

/** Original garment preview, inspired by Algerian velvet jackets, not a cutting pattern.
 * All fabric and embroidery are real 3D meshes in the same units as the dress form.
 */
object Karakou {
    private const val opening=.028
    private const val hem=-.24
    private fun collar(theta:Double):Double {
        val front=abs(atan2(sin(theta),cos(theta)))
        return .735-.23*exp(-front*front/.17)
    }
    private fun jacket(u:Double,v:Double,lift:Double=0.0):V {
        val theta=opening+(2*PI-2*opening)*u
        val y=hem+(collar(theta)-hem)*v
        // Garment ease and gently varying drape away from the dress-form surface.
        val ease=.034+.008*cos(6*theta)*sin(PI*v).pow(2)+.017*(1-v).pow(4)
        return Form.surface(y,theta,ease+lift)
    }
    private fun sleeve(side:Int,u:Double,v:Double,lift:Double=0.0):V {
        val angle=2*PI*u
        val x=side*(.32+.30*v)
        val y=.57-.96*v
        val rx=.165-.073*v+.013*sin(PI*v)+lift
        val rz=.145-.057*v+lift
        return V(x+side*rx*sin(angle),y+.045*cos(angle)*(1-v),
            .016+rz*cos(angle)+.009*sin(5*angle)*sin(PI*v))
    }
    fun parts():List<Part> {
        val out=mutableListOf<Part>()
        fun fabric(name:String,mesh:Mesh){out+=Part("garment-"+name,mesh,SurfaceColor.VELVET)}
        fun gold(name:String,samples:Int=64,r:Double=.0045,path:(Double)->V){
            out+=Part("garment-"+name,tube(samples,r,path),SurfaceColor.GOLD_THREAD)
        }
        fabric("body",grid(96,70,{u,v->jacket(u,v)}))
        gold("hem",96,.005){u->jacket(u,0.0,.006)}
        gold("collar",96,.005){u->jacket(u,1.0,.006)}
        for(side in listOf(-1,1)) {
            val label=if(side<0)"left" else "right"
            val edge=if(side>0)0.0 else 1.0
            gold("front-"+label,64,.006){v->jacket(edge,v,.007)}
            gold("front-inner-"+label,64,.0035){v->jacket(if(side>0).026 else .974,v,.007)}
            fabric("sleeve-"+label,grid(48,52,{u,v->sleeve(side,u,v)}))
            for(i in 0..2)gold("cuff-"+label+"-"+i,64,.004){u->sleeve(side,u,1.0-i*.033,.006)}
            // Stylized embroidered stems and leaves, mirrored on the two front panels.
            for(row in 0..2) {
                val base=.11+row*.25
                fun pos(u:Double,v:Double)=jacket(if(side>0)u else 1-u,v,.009)
                gold("stem-"+label+"-"+row,44,.003){t->pos(.045+.095*sin(PI*t),base+.21*t)}
                for(leaf in 0..2) {
                    val v=base+.035+leaf*.055
                    val center=.075+.055*sin(PI*leaf/3)
                    gold("leaf-"+label+"-"+row+"-"+leaf,30,.0026){t->
                        val a=2*PI*t
                        pos(center+.025*cos(a),v+.027*sin(a))
                    }
                }
            }
            for(row in 0..2)gold("sleeve-vine-"+label+"-"+row,64,.003){
                t->sleeve(side,t,.67+row*.09+.022*sin(6*PI*t),.007)
            }
        }
        return out
    }
}
