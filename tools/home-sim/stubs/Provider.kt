package android.provider
import android.net.Uri
object DocumentsContract { fun getTreeDocumentId(u: Uri) = u.s.substringAfter("/tree/"); fun buildDocumentUriUsingTree(u: Uri, id: String) = Uri("${u.s}/document/$id") }
