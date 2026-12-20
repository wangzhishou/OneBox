/*
 * OneBox is a free AI agent and toolbox for Android
 * Copyright (c) 2026 zhishouwang(网址兽)
 *
 * Origin: OneBox original work, not derived from ImageToolbox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * You should have received a copy of the Apache License
 * along with this program.  If not, see <http://www.apache.org/licenses/LICENSE-2.0>.
 */

package com.shifenmiao.database.ai.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Delete
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
import com.shifenmiao.database.ai.entity.MessageEntity
import com.shifenmiao.database.ai.entity.MessageWithImages
import com.shifenmiao.database.ai.entity.MessageWithSearchResults
import com.shifenmiao.database.ai.entity.MessageWithAllRelations
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.NONE)
    suspend fun insertNew(message: MessageEntity): Long

    @Delete
    suspend fun delete(message: MessageEntity)

    @Query("DELETE FROM message WHERE conversation_id = :conversationId")
    suspend fun deleteMessagesByConversationId(conversationId: String): Int

    @Query("DELETE FROM message WHERE completion_id = :completionId")
    suspend fun deleteMessagesByCompletionId(completionId: String): Int

    @Query("UPDATE message SET title = :title WHERE conversation_id = :conversationId")
    suspend fun updateTitlesByConversationId(conversationId: String, title: String): Int

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at DESC")
    fun getMessagesForConversation(conversationId: String): PagingSource<Int, MessageEntity>

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId AND created_at < :currentTime ORDER BY created_at DESC")
    fun getMessagesBeforeCurrentTime(conversationId: String, currentTime: Long): PagingSource<Int, MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    fun getMessagesByConversationId(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM message ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    fun getMessagesForPage(
        limit: Int,
        offset: Int
    ): List<MessageEntity>

    @Query(
        """
    SELECT *, MIN(created_at) as created_at
    FROM message
    GROUP BY conversation_id
    ORDER BY created_at DESC
    LIMIT :limit OFFSET :offset
    """
    )
    fun getEarliestMessagesForPage(
        limit: Int,
        offset: Int
    ): PagingSource<Int, MessageEntity>

    @Query(
        """
    SELECT *, MIN(created_at) as created_at
    FROM message
    GROUP BY conversation_id
    ORDER BY created_at DESC
    """
    )
    fun getHistoryMessageList(): PagingSource<Int, MessageEntity>

    @Query(
        """
    SELECT *, MIN(created_at) as created_at
    FROM message
    GROUP BY conversation_id
    ORDER BY created_at DESC
    LIMIT :limit OFFSET :offset
    """
    )
    fun getEarliestMessagesForPageFlow(
        limit: Int,
        offset: Int
    ): Flow<List<MessageEntity>>

    @Query("DELETE FROM message")
    suspend fun deleteAll()

    // 同一条错误消息即使被连续重试，也只允许一次进入工具执行阶段。
    @Query("UPDATE message SET tool_calls = '[]' WHERE conversation_id = :conversationId AND completion_id = :completionId AND role = 'assistant' AND tool_calls = ''")
    suspend fun claimRetryTools(conversationId: String, completionId: String): Int

    @Query("DELETE FROM message WHERE conversation_id = :conversationId AND completion_id = :completionId")
    suspend fun deleteReplacedPair(conversationId: String, completionId: String)

    // 先在草稿留下执行标记，避免工具已提交、结果尚未回写时进程退出导致重放。
    @Query("UPDATE message SET tool_calls = :history WHERE id = :id AND completion_id = :completionId")
    suspend fun markToolHistory(id: Int, completionId: String, history: String): Int

    @Transaction
    suspend fun insertQuestionAndAnswer(
        question: MessageEntity,
        answer: MessageEntity,
        replaceCompletionId: String? = null,
    ): Pair<Long, Long> {
        val questionId = insertReplace(question)
        val answerId = insertReplace(answer)
        if (!replaceCompletionId.isNullOrBlank() && replaceCompletionId != answer.completionId) {
            deleteReplacedPair(answer.conversationId, replaceCompletionId)
        }
        return questionId to answerId
    }

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at DESC")
    fun getMessagesFlow(conversationId: String): Flow<List<MessageEntity>>

    @Query(
        """
        SELECT * FROM message
        WHERE conversation_id = :conversationId
          AND (
            expired = 0
            OR completion_id IN (
              SELECT completion_id FROM message
              WHERE conversation_id = :conversationId
                AND role = 'assistant'
                AND (
                  finish_reason LIKE 'error:%'
                  OR (TRIM(answer) LIKE 'HTTP %' AND INSTR(answer, char(10) || 'URL:') > 0)
                  OR TRIM(answer) LIKE 'IO error while%'
                  OR TRIM(answer) LIKE 'Failed to extract error details%'
                  OR TRIM(answer) LIKE 'Connection interrupted before the response completed.%'
                  OR TRIM(answer) LIKE '连接中断，回答未完成。%'
                )
            )
          )
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    fun getMessagesFlowPaged(conversationId: String, limit: Int = 50): Flow<List<MessageEntity>>

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at DESC")
    suspend fun getMessageListOnce(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM message WHERE conversation_id = :conversationId AND created_at < :currentTime ORDER BY created_at DESC LIMIT :limit OFFSET :offset")
    fun getMessagesBeforeCurrentTimeFlow(
        conversationId: String,
        currentTime: Long,
        limit: Int,
        offset: Int
    ): List<MessageEntity>

    @Query("SELECT * FROM message WHERE id = :contentBefore LIMIT 1")
    fun getById(contentBefore: String?): MessageEntity?

    @Query("SELECT * FROM message WHERE question LIKE :searchString OR answer LIKE :searchString ORDER BY created_at DESC")
    fun searchQuestionOrAnswer(searchString: String): Flow<List<MessageEntity>>

    /**
     * 流式草稿增量落库：只更新已生成正文，不动其余列。
     *
     * 用 UPDATE 而不是 REPLACE，避免行被删除重建时连带清掉关联行
     * （图片/搜索结果都是按 message.id 外键挂在这条消息上的）。
     *
     * 条件里的 finish_reason 是草稿哨兵：回合一旦被完成/错误/中断路径原地改写，
     * 排队中的草稿写入（可能在 REPLACE 之后才执行）就更新不到这一行，不会用旧内容
     * 覆盖最终回答。
     */
    @Query(
        "UPDATE message SET answer = :answer, reasoning_content = :reasoning " +
            "WHERE id = :id AND finish_reason = :draftFinishReason"
    )
    suspend fun updateStreamDraft(
        id: Int,
        answer: String,
        reasoning: String,
        draftFinishReason: String,
    ): Int

    /** 按 finish_reason 取某个会话的消息，用于识别上次进程被杀留下的流式草稿。 */
    @Query("SELECT * FROM message WHERE conversation_id = :conversationId AND role = 'assistant' AND finish_reason = :finishReason")
    suspend fun getMessagesByFinishReason(conversationId: String, finishReason: String): List<MessageEntity>

    /** 草稿恢复：补中断标记并改写 finish_reason，避免重复处理。 */
    @Query("UPDATE message SET answer = :answer, finish_reason = :finishReason WHERE id = :id")
    suspend fun updateMessageAnswerAndFinishReason(id: Int, answer: String, finishReason: String): Int

    /**
     * 丢弃未完成回合的草稿行（问题 + 回答一对）。
     *
     * 先在同一事务里确认回答行仍是草稿哨兵，再删两条：这一轮若已被完成/错误路径
     * 原地 REPLACE 过，行就不再是草稿，不能被清理路径误删；用户问题行的 finish_reason
     * 是空串，不能直接用同一个条件过滤。
     */
    @Transaction
    suspend fun deleteDraftPair(questionId: Int, answerId: Int, finishReason: String): Int {
        if (getMessageFinishReason(answerId) != finishReason) return 0
        return deleteMessagesByIds(listOf(questionId, answerId))
    }

    @Query("SELECT finish_reason FROM message WHERE id = :id LIMIT 1")
    suspend fun getMessageFinishReason(id: Int): String?

    @Query("DELETE FROM message WHERE id IN (:ids)")
    suspend fun deleteMessagesByIds(ids: List<Int>): Int

    @Query("SELECT * FROM message WHERE completion_id = :completionId")
    fun queryQuestionAndAnswerByCompletionId(completionId: String): List<MessageEntity>

    /**
     * 流式问答缓存查询：按「问题 + systemPrompt + 引擎/模型」内容键找最新一条有效回答。
     *
     * user/assistant 两条消息共享 completion_id；systemPrompt 落在 conversations 表。
     * [since] 为有效期的起始时间戳（毫秒），永久缓存传 0。
     */
    @Query(
        """
        SELECT a.* FROM message a
        INNER JOIN message q ON q.completion_id = a.completion_id AND q.role = 'user'
        INNER JOIN conversations c ON c.conversation_id = a.conversation_id
        WHERE a.role = 'assistant'
          AND a.expired = 0
          AND a.entry_type = 'STREAM_QA'
          AND a.answer != ''
          AND q.question = :question
          AND c.prompt = :systemPrompt
          AND a.engine = :engine
          AND a.model = :model
          AND a.created_at >= :since
        ORDER BY a.created_at DESC
        LIMIT 1
        """
    )
    suspend fun findLatestStreamAnswer(
        question: String,
        systemPrompt: String,
        engine: String,
        model: String,
        since: Long,
    ): MessageEntity?

    @Query(
        """
        SELECT conversation_id AS conversationId, COUNT(*) AS messageCount
        FROM message
        WHERE expired = 0 AND conversation_id IN (:conversationIds)
        GROUP BY conversation_id
        """
    )
    suspend fun getActiveMessageCountsByConversationIds(
        conversationIds: List<String>
    ): List<ConversationMessageCount>

    @Transaction
    @Query("SELECT * FROM message WHERE id = :messageId")
    suspend fun getMessageWithImages(messageId: Int): MessageWithImages?

    @Transaction
    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    fun getMessagesWithImagesByConversationId(conversationId: String): Flow<List<MessageWithImages>>

    @Transaction
    @Query("SELECT * FROM message WHERE id = :messageId")
    suspend fun getMessageWithSearchResults(messageId: Int): MessageWithSearchResults?

    @Transaction
    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    fun getMessagesWithSearchResultsByConversationId(conversationId: String): Flow<List<MessageWithSearchResults>>

    @Transaction
    @Query("SELECT * FROM message WHERE id = :messageId")
    suspend fun getMessageWithAllRelations(messageId: Int): MessageWithAllRelations?

    @Transaction
    @Query("SELECT * FROM message WHERE conversation_id = :conversationId ORDER BY created_at ASC")
    fun getMessagesWithAllRelationsByConversationId(conversationId: String): Flow<List<MessageWithAllRelations>>

    @Query(
        """
        SELECT DISTINCT question FROM message
        WHERE role = 'user' AND question != ''
        ORDER BY created_at DESC
        LIMIT 50
        """
    )
    fun getRecentDistinctQuestions(): Flow<List<String>>

    @Query(
        """
        SELECT
            COALESCE(SUM(total_tokens), 0) as total_tokens,
            COALESCE(SUM(prompt_tokens), 0) as prompt_tokens,
            COALESCE(SUM(completion_tokens), 0) as completion_tokens,
            COUNT(*) as request_count
        FROM message
        WHERE expired = 0 AND total_tokens > 0 AND role = 'assistant'
        """
    )
    suspend fun getTokenUsageSummary(): TokenUsageSummary?

    @Query(
        """
        SELECT
            model,
            engine,
            SUM(total_tokens) as total_tokens,
            COUNT(*) as request_count
        FROM message
        WHERE expired = 0 AND total_tokens > 0 AND role = 'assistant'
        GROUP BY model, engine
        ORDER BY total_tokens DESC
        """
    )
    suspend fun getTokenUsageByModel(): List<ModelUsageStat>

    @Query(
        """
        SELECT
            conversation_id,
            question,
            title,
            entry_type,
            entry_ref_id,
            model,
            engine,
            total_tokens as total_tokens
        FROM message
        WHERE expired = 0 AND total_tokens > 0 AND role = 'user' AND question != ''
        ORDER BY total_tokens DESC
        LIMIT :limit
        """
    )
    suspend fun getTopTokenQueries(limit: Int = 20): List<TopQueryStat>

    @Query("""
        SELECT m.id, m.answer, m.model, m.created_at AS createdAt
        FROM message m JOIN conversations c ON c.conversation_id = m.conversation_id
        WHERE c.history_visible = 1 AND m.entry_type = :type AND m.entry_ref_id = :action
          AND m.role = 'assistant' AND m.expired = 0 AND m.answer != ''
        ORDER BY m.created_at DESC, m.id DESC LIMIT 50
    """)
    suspend fun getEditorResults(type: String, action: String): List<com.shifenmiao.database.ai.EditorHistoryResult>
}
