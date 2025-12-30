package com.nell.chat.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Telegram-style time formatting utilities
 */
object TimeUtil {
    
    /**
     * Format "last seen" status like Telegram
     * Examples: "online", "last seen just now", "last seen 5 minutes ago", 
     * "last seen at 14:00", "last seen yesterday at 14:00"
     */
    fun formatLastSeen(timestamp: Long, isOnline: Boolean): String {
        if (isOnline) return "в сети"
        if (timestamp == 0L) return "был(а) давно"
        
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        
        return when {
            minutes < 1 -> "был(а) только что"
            minutes < 2 -> "был(а) 1 минуту назад"
            minutes < 5 -> "был(а) $minutes минуты назад"
            minutes < 60 -> "был(а) $minutes минут назад"
            hours < 2 -> "был(а) 1 час назад"
            hours < 5 -> "был(а) $hours часа назад"
            hours < 24 -> "был(а) $hours часов назад"
            days < 2 -> "был(а) вчера в ${formatTime(timestamp)}"
            days < 7 -> "был(а) ${getDayOfWeek(timestamp)} в ${formatTime(timestamp)}"
            else -> "был(а) ${formatDate(timestamp)}"
        }
    }
    
    /**
     * Format message time (HH:mm)
     */
    fun formatMessageTime(timestamp: Long): String {
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        return format.format(Date(timestamp))
    }
    
    /**
     * Format chat list time
     * Today: 14:00
     * This week: Mon, Tue...
     * Older: 12.01.24
     */
    fun formatChatListTime(timestamp: Long): String {
        val now = Calendar.getInstance()
        val messageTime = Calendar.getInstance().apply { timeInMillis = timestamp }
        
        return when {
            isSameDay(now, messageTime) -> formatTime(timestamp)
            isYesterday(now, messageTime) -> "Вчера"
            isSameWeek(now, messageTime) -> getDayOfWeekShort(timestamp)
            else -> formatDateShort(timestamp)
        }
    }
    
    /**
     * Format date header for messages (like Telegram)
     * Today, Yesterday, or full date
     */
    fun formatDateHeader(timestamp: Long): String {
        val now = Calendar.getInstance()
        val messageTime = Calendar.getInstance().apply { timeInMillis = timestamp }
        
        return when {
            isSameDay(now, messageTime) -> "Сегодня"
            isYesterday(now, messageTime) -> "Вчера"
            isSameYear(now, messageTime) -> formatDateMedium(timestamp)
            else -> formatDateFull(timestamp)
        }
    }
    
    private fun formatTime(timestamp: Long): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
    
    private fun formatDate(timestamp: Long): String {
        return SimpleDateFormat("d MMMM", Locale("ru")).format(Date(timestamp))
    }
    
    private fun formatDateShort(timestamp: Long): String {
        return SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(timestamp))
    }
    
    private fun formatDateMedium(timestamp: Long): String {
        return SimpleDateFormat("d MMMM", Locale("ru")).format(Date(timestamp))
    }
    
    private fun formatDateFull(timestamp: Long): String {
        return SimpleDateFormat("d MMMM yyyy", Locale("ru")).format(Date(timestamp))
    }
    
    private fun getDayOfWeek(timestamp: Long): String {
        return SimpleDateFormat("EEEE", Locale("ru")).format(Date(timestamp))
    }
    
    private fun getDayOfWeekShort(timestamp: Long): String {
        val dayName = SimpleDateFormat("EEE", Locale("ru")).format(Date(timestamp))
        return dayName.replaceFirstChar { it.uppercase() }
    }
    
    private fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }
    
    private fun isYesterday(now: Calendar, other: Calendar): Boolean {
        val yesterday = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return isSameDay(yesterday, other)
    }
    
    private fun isSameWeek(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.WEEK_OF_YEAR) == cal2.get(Calendar.WEEK_OF_YEAR)
    }
    
    private fun isSameYear(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
    }
}
