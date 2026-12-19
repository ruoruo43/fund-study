package app.lumos.fund

import android.content.Context
import java.io.File

/** Read the signed catalog, retaining archived paper identity only for resolution and legacy resumes. */
internal class SubjectReader(private val context: Context, private val files: LibraryFiles) {
    private fun catalog(s:Int,papers:List<ExamPaper>):Catalog{
        val source=File(files.root,"fund.sqlite")
        val stamp="catalog-3/$s/${source.length()}/${source.lastModified()}"
        val file=File(context.cacheDir,"course-$s.catalog")
        val cache=android.util.AtomicFile(file)
        if(file.length() in 20L..Catalog.maxBytes.toLong()){
            runCatching{Catalog.decode(cache.readFully(),stamp,papers)}.getOrNull()?.let{return it}
        }
        val id=s.toString()
        // One compact pass yields both ordered paper slots and the earliest source per question.
        val member=HashMap<String,MutableList<String>>(papers.size)
        val first=HashMap<String,Pair<String,Int>>(3200)
        val primary=HashMap<String,Long>(3200)
        val paperIds=papers.associateBy { it.id }
        files.database.rawQuery("""SELECT paper,number,qid,rowid FROM entries
            WHERE paper IN (SELECT id FROM papers WHERE subject=?) ORDER BY paper,number""",arrayOf(id)).use { c->
            while(c.moveToNext()){
                val paper=paperIds.getValue(c.getString(0)).id
                val n=c.getInt(1)
                val qid=c.getString(2)
                val row=c.getLong(3)
                val slots=member.getOrPut(paper){ ArrayList(paperIds.getValue(paper).count) }
                check(slots.size+1==n)
                slots.add(qid)
                if(!paper.startsWith('w')&&row<(primary[qid]?:Long.MAX_VALUE)){
                    first[qid]=paper to n
                    primary[qid]=row
                }
            }
        }
        val keys=HashMap<String,String>(first.size)
        val flags=hashMapOf<String,String>()
        val inferred=hashSetOf<String>()
        val all=files.query("""SELECT id,substr(stem,1,125),topic,answer,kind,options FROM questions NOT INDEXED
            WHERE subject=?""",id){
            val qid=it.getString(0)
            keys[qid]=it.getString(3)
            val (p,n)=first.getValue(qid)
            val stem=it.getString(1)
            val problem=issueOf(it.getString(4),stem,repeatChoices(it.getString(5)))
            if(problem.isNotEmpty())flags[qid]=problem
            val hint=tagTitle(it.getString(2)).ifBlank{
                inferred.add(qid)
                inferredLabel(stem)
            }
            Spot(p,n,qid,stem.compact(),hint.compact(70))
        }
        val fresh=Catalog(all,member,keys,flags,inferred)
        runCatching{
            val bytes=fresh.encode(stamp)
            check(bytes.size<=Catalog.maxBytes)
            val dest=cache.startWrite()
            try{dest.write(bytes);cache.finishWrite(dest)}catch(e:Exception){cache.failWrite(dest);throw e}
        }
        return fresh
    }

    fun load(s: Int): SubjectData {
        require(s in Course.names)
        val id=s.toString()
        val papers=files.query("SELECT id,title,category,received,listed FROM papers WHERE subject=? ORDER BY position",id) {
            ExamPaper(it.getString(0),it.getString(1),it.getString(2),it.getInt(3),if(it.isNull(4))null else it.getInt(4))
        }
        val books=files.query("SELECT id,title,topics FROM documents WHERE subject=? ORDER BY id",id) {
            Book(it.getString(0),it.getString(1),it.getInt(2))
        }
        val topics=files.query("SELECT id,title,doc,chapter,section,subsection,start,end FROM topics WHERE subject=? ORDER BY id",id) {
            val p=it.getInt(6);val end=it.getInt(7)
            Topic(it.getString(0),it.getString(1),it.getString(2),it.getString(3),it.getString(4),it.getString(5),if(p==end)"第 "+p+" 页" else "第 "+p+"–"+end+" 页")
        }
        val (all,member,keys,flags,inferred)=catalog(s,papers)
        val high=files.query("""SELECT paper,number,id,stem,title FROM practice
             WHERE subject=? AND category='高频错题' ORDER BY paper,number""",id) {
            Spot(it.getString(0),it.getInt(1),it.getString(2),it.getString(3).compact(),it.getString(4))
        }
        val highIds=high.mapTo(hashSetOf()){it.qid}
        fun review(before:Boolean):ReviewData {
            val list=files.query("""SELECT r.paper,r.number,r.qid,q.stem,r.previous,a.id,a.wrong,a.last,q.topic
               FROM review r JOIN personal a ON a.id=r.record JOIN questions q ON q.id=r.qid
               WHERE a.subject=? AND a.snapshot=? ORDER BY a.wrong DESC,a.last DESC,r.number""",id,if(before)"before" else "current") { c ->
                val qid=c.getString(2)
                WrongItem(Spot(c.getString(0),c.getInt(1),qid,c.getString(3).compact(),
                    c.getString(8).substringAfterLast(">").compact(35),c.getString(4)),c.getString(5),
                    c.getInt(6),c.getString(7).take(10),qid in highIds)
            }
            return ReviewData(list,high)
        }
        return SubjectData(s,papers,topics,books,review(false),review(true),all,member,papers.filter {it.category=="高频错题"}.sumOf {it.listed ?: 0},keys,flags,inferred)
    }
}
