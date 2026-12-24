.class public Lcom/aptunnel/auto/AutoConfigActivity;
.super Landroid/app/Activity;
.source "AutoConfigActivity.java"


# annotations
.annotation system Ldalvik/annotation/MemberClasses;
    value = {
        Lcom/aptunnel/auto/AutoConfigActivity$Item;
    }
.end annotation


# static fields
.field private static final CONFIG_URL:Ljava/lang/String; = "https://raw.githubusercontent.com/Ris-Project/tunnelvpn/main/configs/configs.json"

.field private static final C_ACCENT:I = -0xd19401

.field private static final C_BADGE:I = -0xe085c3

.field private static final C_BG:I = -0xf1eeea

.field private static final C_DIM:I = -0x655c51

.field private static final C_PANEL:I = -0xe8e4de

.field private static final C_TEXT:I = -0xd0b08


# instance fields
.field private final items:Ljava/util/List;
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "Ljava/util/List<",
            "Lcom/aptunnel/auto/AutoConfigActivity$Item;",
            ">;"
        }
    .end annotation
.end field

.field private listContainer:Landroid/widget/LinearLayout;

.field private final main:Landroid/os/Handler;

.field private progress:Landroid/widget/ProgressBar;

.field private refreshButton:Landroid/widget/Button;

.field private statusView:Landroid/widget/TextView;

.field private updatedView:Landroid/widget/TextView;


# direct methods
.method public constructor <init>()V
    .registers 3

    .line 44
    invoke-direct {p0}, Landroid/app/Activity;-><init>()V

    .line 56
    new-instance v0, Landroid/os/Handler;

    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;

    move-result-object v1

    invoke-direct {v0, v1}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->main:Landroid/os/Handler;

    .line 64
    new-instance v0, Ljava/util/ArrayList;

    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    return-void
.end method

.method static synthetic access$000(Lcom/aptunnel/auto/AutoConfigActivity;)V
    .registers 1

    .line 44
    invoke-direct {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V

    return-void
.end method

.method static synthetic access$100(Ljava/lang/String;)Ljava/lang/String;
    .registers 1
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 44
    invoke-static {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->httpGet(Ljava/lang/String;)Ljava/lang/String;

    move-result-object p0

    return-object p0
.end method

.method static synthetic access$200(Lcom/aptunnel/auto/AutoConfigActivity;Z)V
    .registers 2

    .line 44
    invoke-direct {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->setBusy(Z)V

    return-void
.end method

.method static synthetic access$300(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;
    .registers 1

    .line 44
    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    return-object p0
.end method

.method static synthetic access$400(Lcom/aptunnel/auto/AutoConfigActivity;Ljava/lang/String;J)V
    .registers 4
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 44
    invoke-direct {p0, p1, p2, p3}, Lcom/aptunnel/auto/AutoConfigActivity;->render(Ljava/lang/String;J)V

    return-void
.end method

.method static synthetic access$500(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/os/Handler;
    .registers 1

    .line 44
    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->main:Landroid/os/Handler;

    return-object p0
.end method

.method static synthetic access$700(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    .registers 2

    .line 44
    invoke-direct {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->openConfig(Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    return-void
.end method

.method private buildRow(Lcom/aptunnel/auto/AutoConfigActivity$Item;Z)Landroid/view/View;
    .registers 16

    .line 282
    new-instance v0, Landroid/widget/LinearLayout;

    invoke-direct {v0, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v1, 0x1

    .line 283
    invoke-virtual {v0, v1}, Landroid/widget/LinearLayout;->setOrientation(I)V

    .line 284
    new-instance v2, Landroid/widget/LinearLayout$LayoutParams;

    const/4 v3, -0x1

    const/4 v4, -0x2

    invoke-direct {v2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    const/16 v5, 0x8

    .line 286
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v6

    iput v6, v2, Landroid/widget/LinearLayout$LayoutParams;->bottomMargin:I

    .line 288
    new-instance v6, Landroid/widget/LinearLayout;

    invoke-direct {v6, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    .line 289
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const/16 v7, 0xe

    .line 290
    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v8

    const/16 v9, 0xc

    invoke-direct {p0, v9}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v7

    invoke-direct {p0, v9}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v11

    invoke-virtual {v6, v8, v10, v7, v11}, Landroid/widget/LinearLayout;->setPadding(IIII)V

    .line 291
    new-instance v7, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v7}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v8, -0xe8e4de

    .line 292
    invoke-virtual {v7, v8}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 293
    invoke-direct {p0, v9}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v8

    int-to-float v8, v8

    invoke-virtual {v7, v8}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 294
    invoke-virtual {v6, v7}, Landroid/widget/LinearLayout;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 295
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setClickable(Z)V

    .line 296
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setFocusable(Z)V

    .line 298
    new-instance v7, Landroid/widget/LinearLayout;

    invoke-direct {v7, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v8, 0x0

    .line 299
    invoke-virtual {v7, v8}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const/16 v9, 0x10

    .line 300
    invoke-virtual {v7, v9}, Landroid/widget/LinearLayout;->setGravity(I)V

    .line 302
    new-instance v9, Landroid/widget/TextView;

    invoke-direct {v9, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 303
    iget-object v10, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v10, -0xd0b08

    .line 304
    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v10, 0x41700000    # 15.0f

    .line 305
    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTextSize(F)V

    .line 306
    sget-object v10, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 307
    invoke-virtual {v9, v1}, Landroid/widget/TextView;->setMaxLines(I)V

    .line 308
    sget-object v1, Landroid/text/TextUtils$TruncateAt;->END:Landroid/text/TextUtils$TruncateAt;

    invoke-virtual {v9, v1}, Landroid/widget/TextView;->setEllipsize(Landroid/text/TextUtils$TruncateAt;)V

    .line 309
    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    const/high16 v10, 0x3f800000    # 1.0f

    invoke-direct {v1, v8, v4, v10}, Landroid/widget/LinearLayout$LayoutParams;-><init>(IIF)V

    invoke-virtual {v7, v9, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    const/4 v1, 0x3

    if-eqz p2, :cond_df

    .line 313
    new-instance p2, Landroid/widget/TextView;

    invoke-direct {p2, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 314
    const-string v9, "BARU"

    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 315
    invoke-virtual {p2, v3}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v9, 0x41200000    # 10.0f

    .line 316
    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setTextSize(F)V

    .line 317
    sget-object v9, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 318
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v9

    const/4 v10, 0x2

    invoke-direct {p0, v10}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v11

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v12

    invoke-virtual {p2, v9, v10, v11, v12}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 319
    new-instance v9, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v9}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v10, -0xe085c3

    .line 320
    invoke-virtual {v9, v10}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 321
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    int-to-float v10, v10

    invoke-virtual {v9, v10}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 322
    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 323
    new-instance v9, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v9, v4, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 325
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v5

    iput v5, v9, Landroid/widget/LinearLayout$LayoutParams;->leftMargin:I

    .line 326
    invoke-virtual {v7, p2, v9}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 328
    :cond_df
    new-instance p2, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {p2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {v6, v7, p2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 332
    iget-object p2, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    invoke-static {p2}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result p2

    const-string v5, ""

    if-nez p2, :cond_101

    new-instance p2, Ljava/lang/StringBuilder;

    invoke-direct {p2, v5}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    iget-object v7, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    invoke-virtual {p2, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p2

    goto :goto_102

    :cond_101
    move-object p2, v5

    .line 333
    :goto_102
    iget-object v7, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    invoke-static {v7}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v7

    if-nez v7, :cond_129

    new-instance v7, Ljava/lang/StringBuilder;

    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {v7, p2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v7

    invoke-virtual {p2}, Ljava/lang/String;->length()I

    move-result p2

    if-lez p2, :cond_11b

    const-string v5, "  |  "

    :cond_11b
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    iget-object v5, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    invoke-virtual {p2, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p2

    .line 334
    :cond_129
    invoke-virtual {p2}, Ljava/lang/String;->length()I

    move-result v5

    const/high16 v7, 0x41400000    # 12.0f

    if-lez v5, :cond_151

    .line 335
    new-instance v5, Landroid/widget/TextView;

    invoke-direct {v5, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 336
    invoke-virtual {v5, p2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const p2, -0x655c51

    .line 337
    invoke-virtual {v5, p2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 338
    invoke-virtual {v5, v7}, Landroid/widget/TextView;->setTextSize(F)V

    .line 339
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result p2

    invoke-virtual {v5, v8, p2, v8, v8}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 340
    new-instance p2, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {p2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {v6, v5, p2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 344
    :cond_151
    new-instance p2, Landroid/widget/TextView;

    invoke-direct {p2, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 345
    const-string v1, "Tap untuk memasang config ini"

    invoke-virtual {p2, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v1, -0x704c01

    .line 346
    invoke-virtual {p2, v1}, Landroid/widget/TextView;->setTextColor(I)V

    .line 347
    invoke-virtual {p2, v7}, Landroid/widget/TextView;->setTextSize(F)V

    const/4 v1, 0x6

    .line 348
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p2, v8, v1, v8, v8}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 349
    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v1, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {v6, p2, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 352
    new-instance p2, Lcom/aptunnel/auto/AutoConfigActivity$3;

    invoke-direct {p2, p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity$3;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    invoke-virtual {v6, p2}, Landroid/widget/LinearLayout;->setOnClickListener(Landroid/view/View$OnClickListener;)V

    .line 359
    invoke-virtual {v0, v6}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 360
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-virtual {p1, v0, v2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    return-object v0
.end method

.method private dp(I)I
    .registers 3

    .line 149
    invoke-virtual {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->getResources()Landroid/content/res/Resources;

    move-result-object v0

    invoke-virtual {v0}, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;

    move-result-object v0

    iget v0, v0, Landroid/util/DisplayMetrics;->density:F

    int-to-float p1, p1

    mul-float/2addr p1, v0

    .line 150
    invoke-static {p1}, Ljava/lang/Math;->round(F)I

    move-result p1

    return p1
.end method

.method private fetchList()V
    .registers 4

    const/4 v0, 0x1

    .line 156
    invoke-direct {p0, v0}, Lcom/aptunnel/auto/AutoConfigActivity;->setBusy(Z)V

    .line 157
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const-string v1, "Mengambil daftar config dari admin..."

    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 158
    new-instance v0, Ljava/lang/Thread;

    new-instance v1, Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-direct {v1, p0}, Lcom/aptunnel/auto/AutoConfigActivity$2;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;)V

    const-string v2, "aptunnel-autoconfig"

    invoke-direct {v0, v1, v2}, Ljava/lang/Thread;-><init>(Ljava/lang/Runnable;Ljava/lang/String;)V

    .line 188
    invoke-virtual {v0}, Ljava/lang/Thread;->start()V

    return-void
.end method

.method private static httpGet(Ljava/lang/String;)Ljava/lang/String;
    .registers 4
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 192
    new-instance v0, Ljava/net/URL;

    invoke-direct {v0, p0}, Ljava/net/URL;-><init>(Ljava/lang/String;)V

    invoke-virtual {v0}, Ljava/net/URL;->openConnection()Ljava/net/URLConnection;

    move-result-object p0

    check-cast p0, Ljava/net/HttpURLConnection;

    const/16 v0, 0x3a98

    .line 193
    invoke-virtual {p0, v0}, Ljava/net/HttpURLConnection;->setConnectTimeout(I)V

    .line 194
    invoke-virtual {p0, v0}, Ljava/net/HttpURLConnection;->setReadTimeout(I)V

    .line 195
    const-string v0, "Cache-Control"

    const-string v1, "no-cache"

    invoke-virtual {p0, v0, v1}, Ljava/net/HttpURLConnection;->setRequestProperty(Ljava/lang/String;Ljava/lang/String;)V

    .line 196
    const-string v0, "User-Agent"

    const-string v1, "APTunnel-AutoConfig"

    invoke-virtual {p0, v0, v1}, Ljava/net/HttpURLConnection;->setRequestProperty(Ljava/lang/String;Ljava/lang/String;)V

    .line 197
    invoke-virtual {p0}, Ljava/net/HttpURLConnection;->getResponseCode()I

    move-result v0

    const/16 v1, 0xc8

    if-ne v0, v1, :cond_5b

    .line 201
    new-instance v0, Ljava/io/BufferedReader;

    new-instance v1, Ljava/io/InputStreamReader;

    .line 202
    invoke-virtual {p0}, Ljava/net/HttpURLConnection;->getInputStream()Ljava/io/InputStream;

    move-result-object p0

    sget-object v2, Ljava/nio/charset/StandardCharsets;->UTF_8:Ljava/nio/charset/Charset;

    invoke-direct {v1, p0, v2}, Ljava/io/InputStreamReader;-><init>(Ljava/io/InputStream;Ljava/nio/charset/Charset;)V

    invoke-direct {v0, v1}, Ljava/io/BufferedReader;-><init>(Ljava/io/Reader;)V

    .line 203
    new-instance p0, Ljava/lang/StringBuilder;

    invoke-direct {p0}, Ljava/lang/StringBuilder;-><init>()V

    .line 206
    :goto_3e
    :try_start_3e
    invoke-virtual {v0}, Ljava/io/BufferedReader;->readLine()Ljava/lang/String;

    move-result-object v1

    if-eqz v1, :cond_4e

    .line 207
    invoke-virtual {p0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    const/16 v2, 0xa

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;
    :try_end_4d
    .catchall {:try_start_3e .. :try_end_4d} :catchall_56

    goto :goto_3e

    .line 210
    :cond_4e
    :try_start_4e
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_51
    .catchall {:try_start_4e .. :try_end_51} :catchall_51

    .line 212
    :catchall_51
    invoke-virtual {p0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p0

    return-object p0

    :catchall_56
    move-exception p0

    .line 210
    :try_start_57
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_5a
    .catchall {:try_start_57 .. :try_end_5a} :catchall_5a

    .line 211
    :catchall_5a
    throw p0

    .line 199
    :cond_5b
    new-instance p0, Ljava/lang/Exception;

    new-instance v1, Ljava/lang/StringBuilder;

    const-string v2, "HTTP "

    invoke-direct {v1, v2}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {v1, v0}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    invoke-direct {p0, v0}, Ljava/lang/Exception;-><init>(Ljava/lang/String;)V

    throw p0
.end method

.method private static key(Lcom/aptunnel/auto/AutoConfigActivity$Item;)Ljava/lang/String;
    .registers 3

    .line 380
    new-instance v0, Ljava/lang/StringBuilder;

    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V

    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    const-string v1, "|"

    invoke-virtual {v0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity$Item;->link:Ljava/lang/String;

    invoke-virtual {p0}, Ljava/lang/String;->hashCode()I

    move-result p0

    invoke-static {p0}, Ljava/lang/String;->valueOf(I)Ljava/lang/String;

    move-result-object p0

    invoke-virtual {v0, p0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p0

    invoke-virtual {p0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p0

    return-object p0
.end method

.method private openConfig(Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    .registers 7

    .line 366
    const-string v0, "seen"

    const/4 v1, 0x0

    :try_start_3
    new-instance v2, Landroid/content/Intent;

    const-string v3, "android.intent.action.VIEW"

    iget-object v4, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->link:Ljava/lang/String;

    invoke-static {v4}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;

    move-result-object v4

    invoke-direct {v2, v3, v4}, Landroid/content/Intent;-><init>(Ljava/lang/String;Landroid/net/Uri;)V

    .line 367
    invoke-virtual {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->getPackageName()Ljava/lang/String;

    move-result-object v3

    invoke-virtual {v2, v3}, Landroid/content/Intent;->setPackage(Ljava/lang/String;)Landroid/content/Intent;

    const/high16 v3, 0x10000000

    .line 368
    invoke-virtual {v2, v3}, Landroid/content/Intent;->addFlags(I)Landroid/content/Intent;

    .line 369
    invoke-virtual {p0, v2}, Lcom/aptunnel/auto/AutoConfigActivity;->startActivity(Landroid/content/Intent;)V

    .line 370
    const-string v2, "aptunnel_auto"

    invoke-virtual {p0, v2, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;

    move-result-object v2

    .line 371
    new-instance v3, Ljava/util/HashSet;

    new-instance v4, Ljava/util/HashSet;

    invoke-direct {v4}, Ljava/util/HashSet;-><init>()V

    invoke-interface {v2, v0, v4}, Landroid/content/SharedPreferences;->getStringSet(Ljava/lang/String;Ljava/util/Set;)Ljava/util/Set;

    move-result-object v4

    invoke-direct {v3, v4}, Ljava/util/HashSet;-><init>(Ljava/util/Collection;)V

    .line 372
    invoke-static {p1}, Lcom/aptunnel/auto/AutoConfigActivity;->key(Lcom/aptunnel/auto/AutoConfigActivity$Item;)Ljava/lang/String;

    move-result-object p1

    invoke-interface {v3, p1}, Ljava/util/Set;->add(Ljava/lang/Object;)Z

    .line 373
    invoke-interface {v2}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    invoke-interface {p1, v0, v3}, Landroid/content/SharedPreferences$Editor;->putStringSet(Ljava/lang/String;Ljava/util/Set;)Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    invoke-interface {p1}, Landroid/content/SharedPreferences$Editor;->apply()V
    :try_end_45
    .catchall {:try_start_3 .. :try_end_45} :catchall_46

    goto :goto_4f

    .line 375
    :catchall_46
    const-string p1, "Gagal membuka config."

    invoke-static {p0, p1, v1}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;

    move-result-object p1

    invoke-virtual {p1}, Landroid/widget/Toast;->show()V

    :goto_4f
    return-void
.end method

.method private render(Ljava/lang/String;J)V
    .registers 13
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 218
    new-instance v0, Lorg/json/JSONObject;

    invoke-direct {v0, p1}, Lorg/json/JSONObject;-><init>(Ljava/lang/String;)V

    .line 219
    const-string p1, "updated"

    const/4 v1, 0x0

    invoke-virtual {v0, p1, v1}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object p1

    .line 220
    const-string v2, "configs"

    invoke-virtual {v0, v2}, Lorg/json/JSONObject;->optJSONArray(Ljava/lang/String;)Lorg/json/JSONArray;

    move-result-object v0

    .line 222
    iget-object v2, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v2}, Ljava/util/List;->clear()V

    .line 223
    const-string v2, ""

    const/4 v3, 0x0

    if-eqz v0, :cond_89

    move v4, v3

    .line 224
    :goto_1d
    invoke-virtual {v0}, Lorg/json/JSONArray;->length()I

    move-result v5

    if-ge v4, v5, :cond_89

    .line 225
    invoke-virtual {v0, v4}, Lorg/json/JSONArray;->optJSONObject(I)Lorg/json/JSONObject;

    move-result-object v5

    if-nez v5, :cond_2a

    goto :goto_86

    .line 227
    :cond_2a
    const-string v6, "link"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    .line 228
    invoke-static {v6}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v7

    if-eqz v7, :cond_3b

    goto :goto_86

    .line 229
    :cond_3b
    new-instance v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;

    invoke-direct {v7, v1}, Lcom/aptunnel/auto/AutoConfigActivity$Item;-><init>(Lcom/aptunnel/auto/AutoConfigActivity$1;)V

    .line 230
    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->link:Ljava/lang/String;

    .line 231
    const-string v6, "name"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    .line 232
    iget-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-static {v6}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v6

    if-eqz v6, :cond_69

    new-instance v6, Ljava/lang/StringBuilder;

    const-string v8, "Config "

    invoke-direct {v6, v8}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    add-int/lit8 v8, v4, 0x1

    invoke-virtual {v6, v8}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    .line 233
    :cond_69
    const-string v6, "date"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    .line 234
    const-string v6, "note"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v5

    invoke-virtual {v5}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v5

    iput-object v5, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    .line 235
    iget-object v5, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v5, v7}, Ljava/util/List;->add(Ljava/lang/Object;)Z

    :goto_86
    add-int/lit8 v4, v4, 0x1

    goto :goto_1d

    .line 239
    :cond_89
    const-string v0, "aptunnel_auto"

    invoke-virtual {p0, v0, v3}, Lcom/aptunnel/auto/AutoConfigActivity;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;

    move-result-object v0

    .line 240
    new-instance v1, Ljava/util/HashSet;

    invoke-direct {v1}, Ljava/util/HashSet;-><init>()V

    const-string v4, "seen"

    invoke-interface {v0, v4, v1}, Landroid/content/SharedPreferences;->getStringSet(Ljava/lang/String;Ljava/util/Set;)Ljava/util/Set;

    move-result-object v1

    .line 242
    iget-object v4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    new-instance v5, Ljava/lang/StringBuilder;

    const-string v6, "Sumber: Admin APTunnel (GitHub)"

    invoke-direct {v5, v6}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    .line 243
    invoke-static {p1}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v6

    if-eqz v6, :cond_ab

    move-object p1, v2

    goto :goto_ba

    :cond_ab
    new-instance v6, Ljava/lang/StringBuilder;

    const-string v7, "  |  Diperbarui admin: "

    invoke-direct {v6, v7}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {v6, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    :goto_ba
    invoke-virtual {v5, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    .line 242
    invoke-virtual {v4, p1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 245
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {p1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 246
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-virtual {p1}, Landroid/widget/LinearLayout;->removeAllViews()V

    .line 248
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {p1}, Ljava/util/List;->isEmpty()Z

    move-result p1

    const/4 v2, -0x2

    const/4 v4, -0x1

    const v5, -0x655c51

    if-eqz p1, :cond_107

    .line 249
    new-instance p1, Landroid/widget/TextView;

    invoke-direct {p1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 250
    const-string v1, "Belum ada config otomatis dari admin."

    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 251
    invoke-virtual {p1, v5}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v1, 0x41600000    # 14.0f

    .line 252
    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setTextSize(F)V

    const/16 v1, 0x11

    .line 253
    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setGravity(I)V

    const/16 v1, 0x18

    .line 254
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p1, v3, v1, v3, v3}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 255
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    new-instance v3, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v3, v4, v2}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {v1, p1, v3}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    goto :goto_166

    :cond_107
    move p1, v3

    .line 259
    :goto_108
    iget-object v6, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v6}, Ljava/util/List;->size()I

    move-result v6

    if-ge v3, v6, :cond_137

    .line 260
    iget-object v6, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v6, v3}, Ljava/util/List;->get(I)Ljava/lang/Object;

    move-result-object v6

    check-cast v6, Lcom/aptunnel/auto/AutoConfigActivity$Item;

    .line 261
    invoke-static {v6}, Lcom/aptunnel/auto/AutoConfigActivity;->key(Lcom/aptunnel/auto/AutoConfigActivity$Item;)Ljava/lang/String;

    move-result-object v7

    invoke-interface {v1, v7}, Ljava/util/Set;->contains(Ljava/lang/Object;)Z

    move-result v7

    xor-int/lit8 v7, v7, 0x1

    if-eqz v7, :cond_126

    add-int/lit8 p1, p1, 0x1

    .line 263
    :cond_126
    iget-object v8, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-direct {p0, v6, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->buildRow(Lcom/aptunnel/auto/AutoConfigActivity$Item;Z)Landroid/view/View;

    move-result-object v6

    new-instance v7, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v7, v4, v2}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {v8, v6, v7}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    add-int/lit8 v3, v3, 0x1

    goto :goto_108

    :cond_137
    if-lez p1, :cond_15a

    .line 268
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const v2, -0x842771

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 269
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    new-instance v2, Ljava/lang/StringBuilder;

    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V

    invoke-virtual {v2, p1}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object p1

    const-string v2, " config baru dari admin. Tap untuk memasang."

    invoke-virtual {p1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    invoke-virtual {v1, p1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    goto :goto_166

    .line 271
    :cond_15a
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {p1, v5}, Landroid/widget/TextView;->setTextColor(I)V

    .line 272
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const-string v1, "Semua config sudah terpasang. Tap config untuk memasang ulang."

    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 276
    :goto_166
    invoke-interface {v0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    .line 277
    const-string v0, "last_check"

    invoke-interface {p1, v0, p2, p3}, Landroid/content/SharedPreferences$Editor;->putLong(Ljava/lang/String;J)Landroid/content/SharedPreferences$Editor;

    .line 278
    invoke-interface {p1}, Landroid/content/SharedPreferences$Editor;->apply()V

    return-void
.end method

.method private setBusy(Z)V
    .registers 4

    .line 384
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->progress:Landroid/widget/ProgressBar;

    if-eqz p1, :cond_6

    const/4 v1, 0x0

    goto :goto_8

    :cond_6
    const/16 v1, 0x8

    :goto_8
    invoke-virtual {v0, v1}, Landroid/widget/ProgressBar;->setVisibility(I)V

    .line 385
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    xor-int/lit8 v1, p1, 0x1

    invoke-virtual {v0, v1}, Landroid/widget/Button;->setEnabled(Z)V

    .line 386
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    if-eqz p1, :cond_19

    const-string p1, "Memuat..."

    goto :goto_1b

    :cond_19
    const-string p1, "Perbarui (cek config baru)"

    :goto_1b
    invoke-virtual {v0, p1}, Landroid/widget/Button;->setText(Ljava/lang/CharSequence;)V

    return-void
.end method


# virtual methods
.method protected onCreate(Landroid/os/Bundle;)V
    .registers 13

    .line 75
    invoke-super {p0, p1}, Landroid/app/Activity;->onCreate(Landroid/os/Bundle;)V

    .line 77
    new-instance p1, Landroid/widget/LinearLayout;

    invoke-direct {p1, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v0, 0x1

    .line 78
    invoke-virtual {p1, v0}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const v1, -0xf1eeea

    .line 79
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->setBackgroundColor(I)V

    const/16 v1, 0x10

    .line 80
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v2

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v3

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v4

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p1, v2, v3, v4, v1}, Landroid/widget/LinearLayout;->setPadding(IIII)V

    .line 82
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 83
    const-string v2, "Config Otomatis"

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v2, -0xd0b08

    .line 84
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v2, 0x41b00000    # 22.0f

    .line 85
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextSize(F)V

    .line 86
    sget-object v2, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 87
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 89
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 90
    const-string v2, "Daftar config resmi dari Admin APTunnel. Tap config untuk memasang. Config baru dari admin akan muncul otomatis di layar ini."

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v2, -0x655c51

    .line 91
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v3, 0x41500000    # 13.0f

    .line 92
    invoke-virtual {v1, v3}, Landroid/widget/TextView;->setTextSize(F)V

    const/4 v3, 0x4

    .line 93
    invoke-direct {p0, v3}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v3

    const/16 v4, 0xc

    invoke-direct {p0, v4}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v5

    const/4 v6, 0x0

    invoke-virtual {v1, v6, v3, v6, v5}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 94
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 96
    new-instance v1, Landroid/widget/Button;

    invoke-direct {v1, p0}, Landroid/widget/Button;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    .line 97
    const-string v3, "Perbarui (cek config baru)"

    invoke-virtual {v1, v3}, Landroid/widget/Button;->setText(Ljava/lang/CharSequence;)V

    .line 98
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    const/4 v3, -0x1

    invoke-virtual {v1, v3}, Landroid/widget/Button;->setTextColor(I)V

    .line 99
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    const/high16 v5, 0x41600000    # 14.0f

    invoke-virtual {v1, v5}, Landroid/widget/Button;->setTextSize(F)V

    .line 100
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    invoke-virtual {v1, v6}, Landroid/widget/Button;->setAllCaps(Z)V

    .line 101
    new-instance v1, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v1}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v5, -0xd19401

    .line 102
    invoke-virtual {v1, v5}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 103
    invoke-direct {p0, v4}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v4

    int-to-float v4, v4

    invoke-virtual {v1, v4}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 104
    iget-object v4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    invoke-virtual {v4, v1}, Landroid/widget/Button;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 105
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    new-instance v4, Lcom/aptunnel/auto/AutoConfigActivity$1;

    invoke-direct {v4, p0}, Lcom/aptunnel/auto/AutoConfigActivity$1;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;)V

    invoke-virtual {v1, v4}, Landroid/widget/Button;->setOnClickListener(Landroid/view/View$OnClickListener;)V

    .line 111
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    new-instance v4, Landroid/widget/LinearLayout$LayoutParams;

    const/4 v5, -0x2

    invoke-direct {v4, v3, v5}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {p1, v1, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 114
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    .line 115
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 116
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/high16 v4, 0x41400000    # 12.0f

    invoke-virtual {v1, v4}, Landroid/widget/TextView;->setTextSize(F)V

    .line 117
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/16 v7, 0x8

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v8

    invoke-virtual {v1, v6, v8, v6, v6}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 118
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/16 v8, 0x11

    invoke-virtual {v1, v8}, Landroid/widget/TextView;->setGravity(I)V

    .line 119
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 121
    new-instance v1, Landroid/widget/ProgressBar;

    invoke-direct {v1, p0}, Landroid/widget/ProgressBar;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->progress:Landroid/widget/ProgressBar;

    .line 122
    new-instance v9, Landroid/widget/LinearLayout$LayoutParams;

    const/16 v10, 0x1c

    .line 123
    invoke-direct {p0, v10}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-direct {v9, v3, v10}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 122
    invoke-virtual {p1, v1, v9}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 125
    new-instance v1, Landroid/widget/ScrollView;

    invoke-direct {v1, p0}, Landroid/widget/ScrollView;-><init>(Landroid/content/Context;)V

    .line 126
    invoke-virtual {v1, v0}, Landroid/widget/ScrollView;->setVerticalScrollBarEnabled(Z)V

    .line 127
    new-instance v9, Landroid/widget/LinearLayout;

    invoke-direct {v9, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    iput-object v9, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    .line 128
    invoke-virtual {v9, v0}, Landroid/widget/LinearLayout;->setOrientation(I)V

    .line 129
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v9

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-virtual {v0, v6, v9, v6, v10}, Landroid/widget/LinearLayout;->setPadding(IIII)V

    .line 130
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    new-instance v9, Landroid/view/ViewGroup$LayoutParams;

    invoke-direct {v9, v3, v5}, Landroid/view/ViewGroup$LayoutParams;-><init>(II)V

    invoke-virtual {v1, v0, v9}, Landroid/widget/ScrollView;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 132
    new-instance v0, Landroid/widget/LinearLayout$LayoutParams;

    const/high16 v9, 0x3f800000    # 1.0f

    invoke-direct {v0, v3, v6, v9}, Landroid/widget/LinearLayout$LayoutParams;-><init>(IIF)V

    invoke-virtual {p1, v1, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 135
    new-instance v0, Landroid/widget/TextView;

    invoke-direct {v0, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    .line 136
    invoke-virtual {v0, v2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 137
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {v0, v4}, Landroid/widget/TextView;->setTextSize(F)V

    .line 138
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {v0, v6, v1, v6, v6}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 139
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {v0, v8}, Landroid/widget/TextView;->setGravity(I)V

    .line 140
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v1, v3, v5}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    invoke-virtual {p1, v0, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 143
    invoke-virtual {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->setContentView(Landroid/view/View;)V

    .line 145
    invoke-direct {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V

    return-void
.end method
