package com.example.data.remote

import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import org.json.JSONException
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object ArabicErrorMapper {

    fun describe(error: Throwable, contextHint: String = ""): String {
        if (error is CancellationException && error !is TimeoutCancellationException) {
            return ""
        }
        val displayHint = when (contextHint) {
            "room_create" -> "توليد معرف المسابقة"
            else -> contextHint
        }
        val rootTimeout = generateSequence(error) { it.cause }
            .filterIsInstance<TimeoutCancellationException>()
            .firstOrNull()
        if (rootTimeout != null) {
            return if (displayHint.isNotBlank()) {
                "انتهت مهلة الاتصال ($displayHint). تحقق من سرعة الإنترنت أو الشبكة وأعد المحاولة."
            } else {
                "انتهت مهلة الاتصال بالخادم. تحقق من اتصال الإنترنت وأعد المحاولة."
            }
        }

        val firestoreEx = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreEx != null) {
            return when (firestoreEx.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    if (contextHint == "room_create") {
                        "توليد المعرف السحابي يتطلب حساب مدير معتمد وموافق عليه من المالك. يمكنك استخدام البث المحلي (Wi-Fi) مباشرة في الوقت الحالي."
                    } else {
                        "لا تملك صلاحية تنفيذ هذه العملية أو تم إيقاف الغرفة من مالك البرنامج."
                    }
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "تعذر الوصول إلى الخادم السحابي حالياً. تحقق من اتصال الإنترنت وأعد المحاولة."
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "استغرق الاتصال وقتاً أطول من المعتاد. تحقق من جودة الإنترنت وأعد المحاولة."
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "تعذر العثور على البيانات المطلوبة. تأكد من صحة المعرف أو الرابط."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "انتهت جلسة الدخول. يرجى إعادة تسجيل الدخول والمحاولة مجدداً."
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    "تم تجاوز حد الطلبات مؤقتاً. انتظر قليلاً ثم أعد المحاولة."
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    "العملية غير متاحة في الحالة الحالية للغرفة. حدّث الصفحة وحاول مجدداً."
                FirebaseFirestoreException.Code.ABORTED ->
                    "تعارض مؤقت أثناء تحديث البيانات. أعد المحاولة بعد لحظة."
                else -> "حدث خطأ غير متوقع أثناء الاتصال بالخادم. أعد المحاولة لاحقاً."
            }
        }

        val networkMessage = describeNetworkErrorOrNull(error)
        if (networkMessage != null) return networkMessage

        val argEx = generateSequence(error) { it.cause }
            .filterIsInstance<IllegalArgumentException>()
            .firstOrNull()
        if (argEx != null && !argEx.message.isNullOrBlank() && argEx.message!!.any { it in '\u0600'..'\u06FF' }) {
            return argEx.message!!
        }

        val stateEx = generateSequence(error) { it.cause }
            .filterIsInstance<IllegalStateException>()
            .firstOrNull()
        if (stateEx != null && !stateEx.message.isNullOrBlank() && stateEx.message!!.any { it in '\u0600'..'\u06FF' }) {
            return stateEx.message!!
        }

        val raw = error.message.orEmpty()
        if (raw.isNotBlank() && raw.any { it in '\u0600'..'\u06FF' } && raw.length <= 220) {
            return raw
        }

        return if (displayHint.isNotBlank()) {
            "تعذر إتمام العملية ($displayHint). تحقق من الاتصال وأعد المحاولة."
        } else {
            "حدث خطأ غير متوقع. تحقق من الاتصال وأعد المحاولة."
        }
    }

    fun describeLanError(error: Throwable): String =
        describeNetworkErrorOrNull(error)
            ?: when {
                error is JSONException -> "استجابة غير صالحة من جهاز المدير. تأكد من تحديث التطبيق على الجهازين."
                error.message?.any { it in '\u0600'..'\u06FF' } == true -> error.message!!
                else -> "تعذر الاتصال بجهاز المدير على الشبكة المحلية. تأكد من الاتصال بنفس Wi-Fi."
            }

    private fun describeNetworkErrorOrNull(error: Throwable): String? {
        val cause = generateSequence(error) { it.cause }.firstOrNull {
            it is SocketTimeoutException ||
                it is UnknownHostException ||
                it is ConnectException ||
                it is SSLException ||
                it is SocketException ||
                it is MalformedURLException ||
                it is IOException
        } ?: return null

        return when (cause) {
            is SocketTimeoutException -> "انتهت مهلة انتظار الاستجابة من الشبكة. تأكد من قوة الاتصال وأعد المحاولة."
            is UnknownHostException -> "تعذر العثور على العنوان المطلوب. تحقق من اتصال الإنترنت أو صحة الرابط."
            is ConnectException -> "تعذر الاتصال بالجهاز المضيف. تأكد من تشغيل البث وأن الجهازين على نفس الشبكة."
            is SSLException -> "تعذر إنشاء اتصال آمن. تحقق من تاريخ ووقت الجهاز واتصال الشبكة."
            is MalformedURLException -> "صيغة الرابط المدخل غير صحيحة."
            is SocketException -> "انقطع الاتصال بالشبكة مؤقتاً. أعد المحاولة."
            is IOException -> "حدث خطأ في الاتصال بالشبكة. تحقق من Wi-Fi أو بيانات الهاتف."
            else -> null
        }
    }
}
