package app.lumos.fund

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32

/** Rebuildable, app-private index of immutable question snippets. No user answers or notes.
 * Store a question once and point each ordered paper slot at its integer index. */
internal data class Catalog(
    val all:List<Spot>,val members:Map<String,List<String>>,val keys:Map<String,String>,
    val flags:Map<String,String>,val inferred:Set<String>
){
    fun encode(stamp:String):ByteArray {
        val ordinal=all.withIndex().associate{it.value.qid to it.index}
        val out=ByteArrayOutputStream(all.size*190)
        DataOutputStream(out).use{stream->
            with(stream){
                writeUTF(stamp);writeInt(all.size)
                for(s in all){
                    writeUTF(s.qid);writeUTF(s.paper);writeInt(s.number);writeUTF(s.short);writeUTF(s.hint)
                    writeByte(keys.getValue(s.qid).first().code)
                    writeUTF(flags[s.qid].orEmpty());writeBoolean(s.qid in inferred)
                }
                writeInt(members.size)
                for((paper,items)in members){
                    writeUTF(paper);writeInt(items.size)
                    items.forEach{writeInt(ordinal.getValue(it))}
                }
                val hash=CRC32().apply{update(out.toByteArray())}.value
                writeLong(hash)
            }
        }
        return out.toByteArray()
    }
    companion object{
        const val maxBytes=6_000_000
        fun decode(bytes:ByteArray,stamp:String,papers:List<ExamPaper>):Catalog{
            require(bytes.size in 20..maxBytes)
            val crc=CRC32().apply{update(bytes,0,bytes.size-8)}.value
            require(DataInputStream(ByteArrayInputStream(bytes,bytes.size-8,8)).readLong()==crc)
            val sizes=papers.associate{it.id to it.count}
            return DataInputStream(ByteArrayInputStream(bytes)).use{src->
                with(src){
                    require(readUTF()==stamp)
                    val n=readInt().also{require(it in 1..20_000)}
                    val all=ArrayList<Spot>(n)
                    val keys=HashMap<String,String>(n)
                    val flags=mutableMapOf<String,String>()
                    val inferred=mutableSetOf<String>()
                    repeat(n){
                        val qid=readUTF();val paper=readUTF();val number=readInt()
                        require(number in 1..sizes.getValue(paper))
                        all.add(Spot(paper,number,qid,readUTF(),readUTF()))
                        val answer=readUnsignedByte().toChar()
                        require(answer in 'A'..'D'&&keys.put(qid,answer.toString())==null)
                        val warning=readUTF()
                        if(warning.isNotBlank())flags[qid]=warning
                        if(readBoolean())inferred.add(qid)
                    }
                    val members=HashMap<String,List<String>>(sizes.size)
                    val count=readInt().also{require(it in 1..sizes.size)}
                    repeat(count){
                        val paper=readUTF()
                        val length=readInt()
                        require(length==sizes[paper]&&length in 1..20_000&&paper !in members)
                        members[paper]=List(length){all[readInt()].qid}
                    }
                    require(available()==8&&all.all{members.getValue(it.paper)[it.number-1]==it.qid})
                    require(papers.all{it.count==0||it.id in members})
                    Catalog(all,members,keys,flags,inferred)
                }
            }
        }
    }
}
