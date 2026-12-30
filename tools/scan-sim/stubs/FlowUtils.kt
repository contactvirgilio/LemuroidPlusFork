package com.swordfish.lemuroid.common.coroutines
import kotlinx.coroutines.flow.*
fun <T> Flow<T>.batchWithSizeAndTime(size:Int,time:Int):Flow<List<T>> = flow{ val b=ArrayList<T>(); this@batchWithSizeAndTime.collect(object:FlowCollector<T>{ override suspend fun emit(value:T){ b.add(value); if(b.size>=size){ emitAll(flowOf(b.toList())); b.clear() } } }); if(b.isNotEmpty()) emit(b.toList()) }
