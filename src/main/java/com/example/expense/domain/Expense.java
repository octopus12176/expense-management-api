package com.example.expense.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 経費レコードを表すJPAエンティティ。
 * <p>
 * 金額はBigDecimalで管理される。浮動小数点数を使用しないことで、金銭計算の精度を保証する。
 * 状態遷移ルールと各ステータスでの操作可能性については{@link ExpenseStatus}を参照。
 * </p>
 * <p>
 * <b>編集可能性</b>：DRAFT状態のみ編集可能。
 * SUBMITTED、APPROVED、REJECTED状態での更新はサービス層で禁止される。
 * REJECTED状態の経費は下書きに戻す（DRAFTへ遷移する）ことで再び編集可能になる。
 * </p>
 */
@Entity
@Table(name = "expense")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 金額。
     * <p>
     * 編集可能な状態（DRAFT）でのみ変更可能。
     * APPROVED状態への遷移後は不変。
     * </p>
     */
    @NotNull
    @DecimalMin(value = "0.01")
    @DecimalMax(value = "999999999.99")
    @Column(nullable = false, precision = 11, scale = 2)
    private BigDecimal amount;

    /**
     * カテゴリ。
     * <p>
     * 編集可能な状態（DRAFT）でのみ変更可能。
     * </p>
     */
    @NotNull
    @Size(min = 1, max = 64)
    @Column(nullable = false, length = 64)
    private String category;

    /**
     * 説明。
     * <p>
     * 編集可能な状態（DRAFT）でのみ変更可能。
     * 空文字列は許容される。
     * </p>
     */
    @Size(max = 500)
    @Column(length = 500)
    private String description;

    /**
     * 状態。初期値はDRAFT。
     * <p>
     * 状態遷移ルールについては{@link ExpenseStatus}を参照。
     * サービス層で状態遷移の妥当性が検証される。
     * </p>
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseStatus status = ExpenseStatus.DRAFT;

    /**
     * 作成日時（UTC）。
     * <p>
     * レコード作成時にサービス層がClockを用いて設定し、以降は不変。
     * </p>
     */
    @NotNull
    @Column(nullable = false, columnDefinition = "TIMESTAMP")
    private LocalDateTime createdAt;

    /**
     * 更新日時（UTC）。
     * <p>
     * レコード作成時および更新時にサービス層がClockを用いて設定する。
     * createdAt以上の値が常に保持される。
     * </p>
     */
    @NotNull
    @Column(nullable = false, columnDefinition = "TIMESTAMP")
    private LocalDateTime updatedAt;
}
