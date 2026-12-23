package com.asnproject.asnpdf.ui.screens

import com.asnproject.asnpdf.domain.operations.PageSpec

data class EditPage(val id: Long, val source: Int, val rotation: Int = 0)

fun List<EditPage>.moveItem(fromId: Long, toId: Long): List<EditPage> {
    val from = indexOfFirst { it.id == fromId }
    val to = indexOfFirst { it.id == toId }
    if (from < 0 || to < 0 || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

fun List<EditPage>.rotate(ids: Set<Long>): List<EditPage> =
    map { if (it.id in ids) it.copy(rotation = (it.rotation + 90) % 360) else it }

fun List<EditPage>.remove(ids: Set<Long>): List<EditPage> = filterNot { it.id in ids }

fun List<EditPage>.only(ids: Set<Long>): List<EditPage> = filter { it.id in ids }

fun List<EditPage>.toSpecs(): List<PageSpec> = map { PageSpec(it.source, it.rotation) }
