package com.shiguang.ledger.data

import com.shiguang.ledger.data.entity.AccountEntity
import com.shiguang.ledger.data.entity.CategoryEntity

/**
 * 首次启动写入的默认分类与账户。
 * 只播种一次：靠 categoryDao.count() == 0 判断，用户之后删光了也不会被强塞回来。
 */
object SeedData {

    /** 多账本：迁移脚本 / 首次播种用的占位名，启动后会换成「账本资料」里原来的名字 */
    const val DEFAULT_LEDGER_NAME = "日常账本"
    const val DEFAULT_LEDGER_EMOJI = "📒"

    val expenseCategories: List<Pair<String, String>> = listOf(
        "餐饮" to "🍜",
        "买菜" to "🥬",
        "咖啡" to "☕",
        "交通" to "🚇",
        "购物" to "🛍️",
        "日用" to "🧻",
        "水电" to "💡",
        "房租" to "🏠",
        "通讯" to "📱",
        "医疗" to "💊",
        "学习" to "📚",
        "娱乐" to "🎮",
        "服装" to "👕",
        "美容" to "💄",
        "宠物" to "🐱",
        "人情" to "🎁",
        "旅行" to "✈️",
        "运动" to "🏃",
        "孩子" to "🧸",
        "保险" to "🛡️",
        "数码" to "💻",
        "其他" to "📦"
    )

    val incomeCategories: List<Pair<String, String>> = listOf(
        "工资" to "💰",
        "奖金" to "🎉",
        "兼职" to "💼",
        "理财" to "📈",
        "红包" to "🧧",
        "报销" to "🧾",
        "退款" to "↩️",
        "其他" to "📥"
    )

    /**
     * M1.8 追加的默认分类。
     * 老用户库里已经有上面那批，这里只「补缺」：不动原有分类的名字、图标和顺序，
     * 只在末尾按顺序加进去（见 LedgerRepository.addExtraDefaultCategories）。
     * 新装用户则一次性全播种。
     */
    val extraExpenseCategories: List<Pair<String, String>> = listOf(
        "外卖" to "🛵",
        "零食" to "🍿",
        "水果" to "🍎",
        "打车" to "🚕",
        "加油" to "⛽",
        "停车" to "🅿️",
        "快递" to "📮",
        "理发" to "💇",
        "家具" to "🛋️",
        "维修" to "🔧",
        "订阅" to "📺",
        "学费" to "🎓",
        "母婴" to "🍼",
        "烟酒" to "🍺"
    )

    val extraIncomeCategories: List<Pair<String, String>> = listOf(
        "稿费" to "✍️",
        "分红" to "🏦",
        "利息" to "💹",
        "收租" to "🏠",
        "中奖" to "🎰"
    )

    val accounts: List<Triple<String, String, Int>> = listOf(
        Triple("微信", "💚", AccountType.VIRTUAL),
        Triple("支付宝", "💙", AccountType.VIRTUAL),
        Triple("银行卡", "🏦", AccountType.DEBIT),
        Triple("现金", "💵", AccountType.CASH)
    )

    fun categories(): List<CategoryEntity> = buildList {
        expenseCategories.forEachIndexed { i, (name, emoji) ->
            add(CategoryEntity(name = name, emoji = emoji, type = RecordType.EXPENSE, sortOrder = i))
        }
        incomeCategories.forEachIndexed { i, (name, emoji) ->
            add(CategoryEntity(name = name, emoji = emoji, type = RecordType.INCOME, sortOrder = i))
        }
        // 追加分类接着排，序号不和老分类打架
        extraExpenseCategories.forEachIndexed { i, (name, emoji) ->
            add(
                CategoryEntity(
                    name = name,
                    emoji = emoji,
                    type = RecordType.EXPENSE,
                    sortOrder = expenseCategories.size + i
                )
            )
        }
        extraIncomeCategories.forEachIndexed { i, (name, emoji) ->
            add(
                CategoryEntity(
                    name = name,
                    emoji = emoji,
                    type = RecordType.INCOME,
                    sortOrder = incomeCategories.size + i
                )
            )
        }
    }

    fun accountEntities(): List<AccountEntity> = accounts.mapIndexed { i, (name, emoji, type) ->
        AccountEntity(name = name, emoji = emoji, type = type, sortOrder = i)
    }
}
