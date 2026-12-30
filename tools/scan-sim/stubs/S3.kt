package timber.log
object Timber{ fun e(t:Throwable?,m:String=""){println("ERR $m $t")}; fun e(m:String,t:Any?=null){println("ERR $m $t")}; fun i(m:String){}; fun d(m:String){}; fun w(m:String){} }
