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
.field private static final C_ACCENT:I = -0xd19401

.field private static final C_BADGE:I = -0xe085c3

.field private static final C_BG:I = -0xf1eeea

.field private static final C_DIM:I = -0x655c51

.field private static final C_PANEL:I = -0xe8e4de

.field private static final C_TEXT:I = -0xd0b08

.field private static final SOURCES:[[Ljava/lang/String;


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
.method static constructor <clinit>()V
    .locals 5

    .line 56
    const-string v0, "https://raw.githubusercontent.com/Ris-Project/tunnelvpn/main/configs/configs.json?t="

    const-string v1, "raw"

    filled-new-array {v0, v1}, [Ljava/lang/String;

    move-result-object v0

    .line 57
    const-string v2, "https://cdn.jsdelivr.net/gh/Ris-Project/tunnelvpn@main/configs/configs.json?t="

    filled-new-array {v2, v1}, [Ljava/lang/String;

    move-result-object v1

    .line 58
    const-string v2, "https://api.github.com/repos/Ris-Project/tunnelvpn/contents/configs/configs.json?ref=main&t="

    const-string v3, "api"

    filled-new-array {v2, v3}, [Ljava/lang/String;

    move-result-object v2

    const/4 v3, 0x3

    new-array v3, v3, [[Ljava/lang/String;

    const/4 v4, 0x0

    aput-object v0, v3, v4

    const/4 v0, 0x1

    aput-object v1, v3, v0

    const/4 v0, 0x2

    aput-object v2, v3, v0

    .line 55
    sput-object v3, Lcom/aptunnel/auto/AutoConfigActivity;->SOURCES:[[Ljava/lang/String;

    return-void
.end method

.method public constructor <init>()V
    .locals 2

    .line 51
    invoke-direct {p0}, Landroid/app/Activity;-><init>()V

    .line 68
    new-instance v0, Landroid/os/Handler;

    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;

    move-result-object v1

    invoke-direct {v0, v1}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->main:Landroid/os/Handler;

    .line 76
    new-instance v0, Ljava/util/ArrayList;

    invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    return-void
.end method

.method static synthetic access$0(Lcom/aptunnel/auto/AutoConfigActivity;)V
    .locals 0

    .line 167
    invoke-direct {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V

    return-void
.end method

.method static synthetic access$1()[[Ljava/lang/String;
    .locals 1

    .line 55
    sget-object v0, Lcom/aptunnel/auto/AutoConfigActivity;->SOURCES:[[Ljava/lang/String;

    return-object v0
.end method

.method static synthetic access$2(Ljava/lang/String;)Ljava/lang/String;
    .locals 0
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 230
    invoke-static {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->httpGet(Ljava/lang/String;)Ljava/lang/String;

    move-result-object p0

    return-object p0
.end method

.method static synthetic access$3(Ljava/lang/String;)Ljava/lang/String;
    .locals 0
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 215
    invoke-static {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->unwrapApi(Ljava/lang/String;)Ljava/lang/String;

    move-result-object p0

    return-object p0
.end method

.method static synthetic access$4(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/os/Handler;
    .locals 0

    .line 68
    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->main:Landroid/os/Handler;

    return-object p0
.end method

.method static synthetic access$5(Lcom/aptunnel/auto/AutoConfigActivity;Z)V
    .locals 0

    .line 425
    invoke-direct {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->setBusy(Z)V

    return-void
.end method

.method static synthetic access$6(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;
    .locals 0

    .line 71
    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    return-object p0
.end method

.method static synthetic access$7(Lcom/aptunnel/auto/AutoConfigActivity;Ljava/lang/String;JI)V
    .locals 0
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 257
    invoke-direct {p0, p1, p2, p3, p4}, Lcom/aptunnel/auto/AutoConfigActivity;->render(Ljava/lang/String;JI)V

    return-void
.end method

.method static synthetic access$8(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    .locals 0

    .line 406
    invoke-direct {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->openConfig(Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    return-void
.end method

.method private buildRow(Lcom/aptunnel/auto/AutoConfigActivity$Item;Z)Landroid/view/View;
    .locals 13

    .line 324
    new-instance v0, Landroid/widget/LinearLayout;

    invoke-direct {v0, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v1, 0x1

    .line 325
    invoke-virtual {v0, v1}, Landroid/widget/LinearLayout;->setOrientation(I)V

    .line 326
    new-instance v2, Landroid/widget/LinearLayout$LayoutParams;

    const/4 v3, -0x1

    const/4 v4, -0x2

    invoke-direct {v2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    const/16 v5, 0x8

    .line 328
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v6

    iput v6, v2, Landroid/widget/LinearLayout$LayoutParams;->bottomMargin:I

    .line 330
    new-instance v6, Landroid/widget/LinearLayout;

    invoke-direct {v6, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    .line 331
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const/16 v7, 0xe

    .line 332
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

    .line 333
    new-instance v7, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v7}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v8, -0xe8e4de

    .line 334
    invoke-virtual {v7, v8}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 335
    invoke-direct {p0, v9}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v8

    int-to-float v8, v8

    invoke-virtual {v7, v8}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 336
    invoke-virtual {v6, v7}, Landroid/widget/LinearLayout;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 337
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setClickable(Z)V

    .line 338
    invoke-virtual {v6, v1}, Landroid/widget/LinearLayout;->setFocusable(Z)V

    .line 340
    new-instance v7, Landroid/widget/LinearLayout;

    invoke-direct {v7, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v8, 0x0

    .line 341
    invoke-virtual {v7, v8}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const/16 v9, 0x10

    .line 342
    invoke-virtual {v7, v9}, Landroid/widget/LinearLayout;->setGravity(I)V

    .line 344
    new-instance v9, Landroid/widget/TextView;

    invoke-direct {v9, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 345
    iget-object v10, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v10, -0xd0b08

    .line 346
    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v10, 0x41700000    # 15.0f

    .line 347
    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTextSize(F)V

    .line 348
    sget-object v10, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {v9, v10}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 349
    invoke-virtual {v9, v1}, Landroid/widget/TextView;->setMaxLines(I)V

    .line 350
    sget-object v1, Landroid/text/TextUtils$TruncateAt;->END:Landroid/text/TextUtils$TruncateAt;

    invoke-virtual {v9, v1}, Landroid/widget/TextView;->setEllipsize(Landroid/text/TextUtils$TruncateAt;)V

    .line 351
    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    const/high16 v10, 0x3f800000    # 1.0f

    .line 352
    invoke-direct {v1, v8, v4, v10}, Landroid/widget/LinearLayout$LayoutParams;-><init>(IIF)V

    .line 351
    invoke-virtual {v7, v9, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    const/4 v1, 0x3

    if-eqz p2, :cond_0

    .line 355
    new-instance p2, Landroid/widget/TextView;

    invoke-direct {p2, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 356
    const-string v9, "BARU"

    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 357
    invoke-virtual {p2, v3}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v9, 0x41200000    # 10.0f

    .line 358
    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setTextSize(F)V

    .line 359
    sget-object v9, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 360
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

    .line 361
    new-instance v9, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v9}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v10, -0xe085c3

    .line 362
    invoke-virtual {v9, v10}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 363
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    int-to-float v10, v10

    invoke-virtual {v9, v10}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 364
    invoke-virtual {p2, v9}, Landroid/widget/TextView;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 365
    new-instance v9, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v9, v4, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 367
    invoke-direct {p0, v5}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v5

    iput v5, v9, Landroid/widget/LinearLayout$LayoutParams;->leftMargin:I

    .line 368
    invoke-virtual {v7, p2, v9}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 370
    :cond_0
    new-instance p2, Landroid/widget/LinearLayout$LayoutParams;

    .line 371
    invoke-direct {p2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 370
    invoke-virtual {v6, v7, p2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 374
    iget-object p2, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    invoke-static {p2}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result p2

    const-string v5, ""

    if-nez p2, :cond_1

    new-instance p2, Ljava/lang/StringBuilder;

    invoke-direct {p2, v5}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    iget-object v7, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    invoke-virtual {p2, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p2

    goto :goto_0

    :cond_1
    move-object p2, v5

    .line 375
    :goto_0
    iget-object v7, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    invoke-static {v7}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v7

    if-nez v7, :cond_3

    new-instance v7, Ljava/lang/StringBuilder;

    invoke-static {p2}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;

    move-result-object v9

    invoke-direct {v7, v9}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {p2}, Ljava/lang/String;->length()I

    move-result p2

    if-lez p2, :cond_2

    const-string v5, "  |  "

    :cond_2
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    iget-object v5, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    invoke-virtual {p2, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p2

    invoke-virtual {p2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p2

    .line 376
    :cond_3
    invoke-virtual {p2}, Ljava/lang/String;->length()I

    move-result v5

    const/high16 v7, 0x41400000    # 12.0f

    if-lez v5, :cond_4

    .line 377
    new-instance v5, Landroid/widget/TextView;

    invoke-direct {v5, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 378
    invoke-virtual {v5, p2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const p2, -0x655c51

    .line 379
    invoke-virtual {v5, p2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 380
    invoke-virtual {v5, v7}, Landroid/widget/TextView;->setTextSize(F)V

    .line 381
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result p2

    invoke-virtual {v5, v8, p2, v8, v8}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 382
    new-instance p2, Landroid/widget/LinearLayout$LayoutParams;

    .line 383
    invoke-direct {p2, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 382
    invoke-virtual {v6, v5, p2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 386
    :cond_4
    new-instance p2, Landroid/widget/TextView;

    invoke-direct {p2, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 387
    const-string v1, "Tap untuk memasang config ini"

    invoke-virtual {p2, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v1, -0x704c01

    .line 388
    invoke-virtual {p2, v1}, Landroid/widget/TextView;->setTextColor(I)V

    .line 389
    invoke-virtual {p2, v7}, Landroid/widget/TextView;->setTextSize(F)V

    const/4 v1, 0x6

    .line 390
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p2, v8, v1, v8, v8}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 391
    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    .line 392
    invoke-direct {v1, v3, v4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 391
    invoke-virtual {v6, p2, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 394
    new-instance p2, Lcom/aptunnel/auto/AutoConfigActivity$3;

    invoke-direct {p2, p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity$3;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    invoke-virtual {v6, p2}, Landroid/widget/LinearLayout;->setOnClickListener(Landroid/view/View$OnClickListener;)V

    .line 401
    invoke-virtual {v0, v6}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 402
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-virtual {p1, v0, v2}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    return-object v0
.end method

.method private dp(I)I
    .locals 1

    .line 161
    invoke-virtual {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->getResources()Landroid/content/res/Resources;

    move-result-object v0

    invoke-virtual {v0}, Landroid/content/res/Resources;->getDisplayMetrics()Landroid/util/DisplayMetrics;

    move-result-object v0

    iget v0, v0, Landroid/util/DisplayMetrics;->density:F

    int-to-float p1, p1

    mul-float p1, p1, v0

    .line 162
    invoke-static {p1}, Ljava/lang/Math;->round(F)I

    move-result p1

    return p1
.end method

.method private fetchList()V
    .locals 3

    const/4 v0, 0x1

    .line 168
    invoke-direct {p0, v0}, Lcom/aptunnel/auto/AutoConfigActivity;->setBusy(Z)V

    .line 169
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const-string v1, "Mengambil daftar config dari admin..."

    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 170
    new-instance v0, Ljava/lang/Thread;

    new-instance v1, Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-direct {v1, p0}, Lcom/aptunnel/auto/AutoConfigActivity$2;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;)V

    .line 211
    const-string v2, "aptunnel-autoconfig"

    .line 170
    invoke-direct {v0, v1, v2}, Ljava/lang/Thread;-><init>(Ljava/lang/Runnable;Ljava/lang/String;)V

    .line 211
    invoke-virtual {v0}, Ljava/lang/Thread;->start()V

    return-void
.end method

.method private static httpGet(Ljava/lang/String;)Ljava/lang/String;
    .locals 3
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 231
    new-instance v0, Ljava/net/URL;

    invoke-direct {v0, p0}, Ljava/net/URL;-><init>(Ljava/lang/String;)V

    invoke-virtual {v0}, Ljava/net/URL;->openConnection()Ljava/net/URLConnection;

    move-result-object p0

    check-cast p0, Ljava/net/HttpURLConnection;

    const/16 v0, 0x2710

    .line 232
    invoke-virtual {p0, v0}, Ljava/net/HttpURLConnection;->setConnectTimeout(I)V

    const/16 v0, 0x2ee0

    .line 233
    invoke-virtual {p0, v0}, Ljava/net/HttpURLConnection;->setReadTimeout(I)V

    .line 234
    const-string v0, "Cache-Control"

    const-string v1, "no-cache"

    invoke-virtual {p0, v0, v1}, Ljava/net/HttpURLConnection;->setRequestProperty(Ljava/lang/String;Ljava/lang/String;)V

    .line 235
    const-string v0, "Accept"

    const-string v1, "*/*"

    invoke-virtual {p0, v0, v1}, Ljava/net/HttpURLConnection;->setRequestProperty(Ljava/lang/String;Ljava/lang/String;)V

    .line 236
    const-string v0, "User-Agent"

    const-string v1, "APTunnel-AutoConfig"

    invoke-virtual {p0, v0, v1}, Ljava/net/HttpURLConnection;->setRequestProperty(Ljava/lang/String;Ljava/lang/String;)V

    .line 237
    invoke-virtual {p0}, Ljava/net/HttpURLConnection;->getResponseCode()I

    move-result v0

    const/16 v1, 0xc8

    if-ne v0, v1, :cond_1

    .line 241
    new-instance v0, Ljava/io/BufferedReader;

    .line 242
    new-instance v1, Ljava/io/InputStreamReader;

    invoke-virtual {p0}, Ljava/net/HttpURLConnection;->getInputStream()Ljava/io/InputStream;

    move-result-object p0

    sget-object v2, Ljava/nio/charset/StandardCharsets;->UTF_8:Ljava/nio/charset/Charset;

    invoke-direct {v1, p0, v2}, Ljava/io/InputStreamReader;-><init>(Ljava/io/InputStream;Ljava/nio/charset/Charset;)V

    .line 241
    invoke-direct {v0, v1}, Ljava/io/BufferedReader;-><init>(Ljava/io/Reader;)V

    .line 243
    new-instance p0, Ljava/lang/StringBuilder;

    invoke-direct {p0}, Ljava/lang/StringBuilder;-><init>()V

    .line 246
    :goto_0
    :try_start_0
    invoke-virtual {v0}, Ljava/io/BufferedReader;->readLine()Ljava/lang/String;

    move-result-object v1
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_1

    if-nez v1, :cond_0

    .line 250
    :try_start_1
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    .line 252
    :catchall_0
    invoke-virtual {p0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p0

    return-object p0

    .line 247
    :cond_0
    :try_start_2
    invoke-virtual {p0, v1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    const/16 v2, 0xa

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;
    :try_end_2
    .catchall {:try_start_2 .. :try_end_2} :catchall_1

    goto :goto_0

    :catchall_1
    move-exception p0

    .line 250
    :try_start_3
    invoke-virtual {v0}, Ljava/io/BufferedReader;->close()V
    :try_end_3
    .catchall {:try_start_3 .. :try_end_3} :catchall_2

    .line 251
    :catchall_2
    throw p0

    .line 239
    :cond_1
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
    .locals 2

    .line 422
    new-instance v0, Ljava/lang/StringBuilder;

    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-static {v1}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;

    move-result-object v1

    invoke-direct {v0, v1}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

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
    .locals 5

    .line 408
    const-string v0, "seen"

    const/4 v1, 0x0

    :try_start_0
    new-instance v2, Landroid/content/Intent;

    const-string v3, "android.intent.action.VIEW"

    iget-object v4, p1, Lcom/aptunnel/auto/AutoConfigActivity$Item;->link:Ljava/lang/String;

    invoke-static {v4}, Landroid/net/Uri;->parse(Ljava/lang/String;)Landroid/net/Uri;

    move-result-object v4

    invoke-direct {v2, v3, v4}, Landroid/content/Intent;-><init>(Ljava/lang/String;Landroid/net/Uri;)V

    .line 409
    invoke-virtual {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->getPackageName()Ljava/lang/String;

    move-result-object v3

    invoke-virtual {v2, v3}, Landroid/content/Intent;->setPackage(Ljava/lang/String;)Landroid/content/Intent;

    const/high16 v3, 0x10000000

    .line 410
    invoke-virtual {v2, v3}, Landroid/content/Intent;->addFlags(I)Landroid/content/Intent;

    .line 411
    invoke-virtual {p0, v2}, Lcom/aptunnel/auto/AutoConfigActivity;->startActivity(Landroid/content/Intent;)V

    .line 412
    const-string v2, "aptunnel_auto"

    invoke-virtual {p0, v2, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;

    move-result-object v2

    .line 413
    new-instance v3, Ljava/util/HashSet;

    new-instance v4, Ljava/util/HashSet;

    invoke-direct {v4}, Ljava/util/HashSet;-><init>()V

    invoke-interface {v2, v0, v4}, Landroid/content/SharedPreferences;->getStringSet(Ljava/lang/String;Ljava/util/Set;)Ljava/util/Set;

    move-result-object v4

    invoke-direct {v3, v4}, Ljava/util/HashSet;-><init>(Ljava/util/Collection;)V

    .line 414
    invoke-static {p1}, Lcom/aptunnel/auto/AutoConfigActivity;->key(Lcom/aptunnel/auto/AutoConfigActivity$Item;)Ljava/lang/String;

    move-result-object p1

    invoke-interface {v3, p1}, Ljava/util/Set;->add(Ljava/lang/Object;)Z

    .line 415
    invoke-interface {v2}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    invoke-interface {p1, v0, v3}, Landroid/content/SharedPreferences$Editor;->putStringSet(Ljava/lang/String;Ljava/util/Set;)Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    invoke-interface {p1}, Landroid/content/SharedPreferences$Editor;->apply()V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    goto :goto_0

    .line 417
    :catchall_0
    const-string p1, "Gagal membuka config."

    invoke-static {p0, p1, v1}, Landroid/widget/Toast;->makeText(Landroid/content/Context;Ljava/lang/CharSequence;I)Landroid/widget/Toast;

    move-result-object p1

    invoke-virtual {p1}, Landroid/widget/Toast;->show()V

    :goto_0
    return-void
.end method

.method private render(Ljava/lang/String;JI)V
    .locals 9
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 258
    new-instance v0, Lorg/json/JSONObject;

    invoke-direct {v0, p1}, Lorg/json/JSONObject;-><init>(Ljava/lang/String;)V

    .line 259
    const-string p1, "updated"

    const/4 v1, 0x0

    invoke-virtual {v0, p1, v1}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object p1

    .line 260
    const-string v2, "configs"

    invoke-virtual {v0, v2}, Lorg/json/JSONObject;->optJSONArray(Ljava/lang/String;)Lorg/json/JSONArray;

    move-result-object v0

    .line 262
    iget-object v2, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v2}, Ljava/util/List;->clear()V

    .line 263
    const-string v2, ""

    const/4 v3, 0x0

    if-eqz v0, :cond_4

    const/4 v4, 0x0

    .line 264
    :goto_0
    invoke-virtual {v0}, Lorg/json/JSONArray;->length()I

    move-result v5

    if-lt v4, v5, :cond_0

    goto :goto_2

    .line 265
    :cond_0
    invoke-virtual {v0, v4}, Lorg/json/JSONArray;->optJSONObject(I)Lorg/json/JSONObject;

    move-result-object v5

    if-nez v5, :cond_1

    goto :goto_1

    .line 267
    :cond_1
    const-string v6, "link"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    .line 268
    invoke-static {v6}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v7

    if-eqz v7, :cond_2

    goto :goto_1

    .line 269
    :cond_2
    new-instance v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;

    invoke-direct {v7, v1}, Lcom/aptunnel/auto/AutoConfigActivity$Item;-><init>(Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    .line 270
    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->link:Ljava/lang/String;

    .line 271
    const-string v6, "name"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    .line 272
    iget-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    invoke-static {v6}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v6

    if-eqz v6, :cond_3

    new-instance v6, Ljava/lang/StringBuilder;

    const-string v8, "Config "

    invoke-direct {v6, v8}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    add-int/lit8 v8, v4, 0x1

    invoke-virtual {v6, v8}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->name:Ljava/lang/String;

    .line 273
    :cond_3
    const-string v6, "date"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v6

    iput-object v6, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->date:Ljava/lang/String;

    .line 274
    const-string v6, "note"

    invoke-virtual {v5, v6, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v5

    invoke-virtual {v5}, Ljava/lang/String;->trim()Ljava/lang/String;

    move-result-object v5

    iput-object v5, v7, Lcom/aptunnel/auto/AutoConfigActivity$Item;->note:Ljava/lang/String;

    .line 275
    iget-object v5, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v5, v7}, Ljava/util/List;->add(Ljava/lang/Object;)Z

    :goto_1
    add-int/lit8 v4, v4, 0x1

    goto :goto_0

    .line 279
    :cond_4
    :goto_2
    const-string v0, "aptunnel_auto"

    invoke-virtual {p0, v0, v3}, Lcom/aptunnel/auto/AutoConfigActivity;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;

    move-result-object v0

    .line 280
    new-instance v1, Ljava/util/HashSet;

    invoke-direct {v1}, Ljava/util/HashSet;-><init>()V

    const-string v4, "seen"

    invoke-interface {v0, v4, v1}, Landroid/content/SharedPreferences;->getStringSet(Ljava/lang/String;Ljava/util/Set;)Ljava/util/Set;

    move-result-object v1

    .line 282
    iget-object v4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    new-instance v5, Ljava/lang/StringBuilder;

    const-string v6, "Sumber: Admin APTunnel (GitHub"

    invoke-direct {v5, v6}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    const/4 v6, 0x1

    if-le p4, v6, :cond_5

    .line 283
    new-instance v7, Ljava/lang/StringBuilder;

    const-string v8, " - mirror "

    invoke-direct {v7, v8}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {v7, p4}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object p4

    invoke-virtual {p4}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p4

    goto :goto_3

    :cond_5
    move-object p4, v2

    :goto_3
    invoke-virtual {v5, p4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p4

    .line 284
    const-string v5, ")"

    invoke-virtual {p4, v5}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p4

    .line 285
    invoke-static {p1}, Landroid/text/TextUtils;->isEmpty(Ljava/lang/CharSequence;)Z

    move-result v5

    if-eqz v5, :cond_6

    move-object p1, v2

    goto :goto_4

    :cond_6
    new-instance v5, Ljava/lang/StringBuilder;

    const-string v7, "  |  Diperbarui admin: "

    invoke-direct {v5, v7}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {v5, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    :goto_4
    invoke-virtual {p4, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    .line 282
    invoke-virtual {v4, p1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 287
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {p1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 288
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-virtual {p1}, Landroid/widget/LinearLayout;->removeAllViews()V

    .line 290
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {p1}, Ljava/util/List;->isEmpty()Z

    move-result p1

    const/4 p4, -0x2

    const/4 v2, -0x1

    const v4, -0x655c51

    if-eqz p1, :cond_7

    .line 291
    new-instance p1, Landroid/widget/TextView;

    invoke-direct {p1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 292
    const-string v1, "Belum ada config otomatis dari admin."

    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 293
    invoke-virtual {p1, v4}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v1, 0x41600000    # 14.0f

    .line 294
    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setTextSize(F)V

    const/16 v1, 0x11

    .line 295
    invoke-virtual {p1, v1}, Landroid/widget/TextView;->setGravity(I)V

    const/16 v1, 0x18

    .line 296
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p1, v3, v1, v3, v3}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 297
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    new-instance v3, Landroid/widget/LinearLayout$LayoutParams;

    .line 298
    invoke-direct {v3, v2, p4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 297
    invoke-virtual {v1, p1, v3}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    goto :goto_6

    :cond_7
    const/4 p1, 0x0

    .line 301
    :goto_5
    iget-object v5, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v5}, Ljava/util/List;->size()I

    move-result v5

    if-lt v3, v5, :cond_9

    if-lez p1, :cond_8

    .line 310
    iget-object p4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const v1, -0x842771

    invoke-virtual {p4, v1}, Landroid/widget/TextView;->setTextColor(I)V

    .line 311
    iget-object p4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    new-instance v1, Ljava/lang/StringBuilder;

    invoke-static {p1}, Ljava/lang/String;->valueOf(I)Ljava/lang/String;

    move-result-object p1

    invoke-direct {v1, p1}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    const-string p1, " config baru dari admin. Tap untuk memasang."

    invoke-virtual {v1, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object p1

    invoke-virtual {p1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object p1

    invoke-virtual {p4, p1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    goto :goto_6

    .line 313
    :cond_8
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {p1, v4}, Landroid/widget/TextView;->setTextColor(I)V

    .line 314
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    const-string p4, "Semua config sudah terpasang. Tap config untuk memasang ulang."

    invoke-virtual {p1, p4}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    .line 318
    :goto_6
    invoke-interface {v0}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences$Editor;

    move-result-object p1

    .line 319
    const-string p4, "last_check"

    invoke-interface {p1, p4, p2, p3}, Landroid/content/SharedPreferences$Editor;->putLong(Ljava/lang/String;J)Landroid/content/SharedPreferences$Editor;

    .line 320
    invoke-interface {p1}, Landroid/content/SharedPreferences$Editor;->apply()V

    return-void

    .line 302
    :cond_9
    iget-object v5, p0, Lcom/aptunnel/auto/AutoConfigActivity;->items:Ljava/util/List;

    invoke-interface {v5, v3}, Ljava/util/List;->get(I)Ljava/lang/Object;

    move-result-object v5

    check-cast v5, Lcom/aptunnel/auto/AutoConfigActivity$Item;

    .line 303
    invoke-static {v5}, Lcom/aptunnel/auto/AutoConfigActivity;->key(Lcom/aptunnel/auto/AutoConfigActivity$Item;)Ljava/lang/String;

    move-result-object v7

    invoke-interface {v1, v7}, Ljava/util/Set;->contains(Ljava/lang/Object;)Z

    move-result v7

    xor-int/2addr v7, v6

    if-eqz v7, :cond_a

    add-int/lit8 p1, p1, 0x1

    .line 305
    :cond_a
    iget-object v8, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-direct {p0, v5, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->buildRow(Lcom/aptunnel/auto/AutoConfigActivity$Item;Z)Landroid/view/View;

    move-result-object v5

    .line 306
    new-instance v7, Landroid/widget/LinearLayout$LayoutParams;

    invoke-direct {v7, v2, p4}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 305
    invoke-virtual {v8, v5, v7}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    add-int/lit8 v3, v3, 0x1

    goto :goto_5
.end method

.method private setBusy(Z)V
    .locals 2

    .line 426
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->progress:Landroid/widget/ProgressBar;

    if-eqz p1, :cond_0

    const/4 v1, 0x0

    goto :goto_0

    :cond_0
    const/16 v1, 0x8

    :goto_0
    invoke-virtual {v0, v1}, Landroid/widget/ProgressBar;->setVisibility(I)V

    .line 427
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    xor-int/lit8 v1, p1, 0x1

    invoke-virtual {v0, v1}, Landroid/widget/Button;->setEnabled(Z)V

    .line 428
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    if-eqz p1, :cond_1

    const-string p1, "Memuat..."

    goto :goto_1

    :cond_1
    const-string p1, "Perbarui (cek config baru)"

    :goto_1
    invoke-virtual {v0, p1}, Landroid/widget/Button;->setText(Ljava/lang/CharSequence;)V

    return-void
.end method

.method private static unwrapApi(Ljava/lang/String;)Ljava/lang/String;
    .locals 3
    .annotation system Ldalvik/annotation/Throws;
        value = {
            Ljava/lang/Exception;
        }
    .end annotation

    .line 216
    new-instance v0, Lorg/json/JSONObject;

    invoke-direct {v0, p0}, Lorg/json/JSONObject;-><init>(Ljava/lang/String;)V

    .line 217
    const-string p0, "content"

    const-string v1, ""

    invoke-virtual {v0, p0, v1}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object p0

    .line 218
    invoke-virtual {p0}, Ljava/lang/String;->length()I

    move-result v1

    if-eqz v1, :cond_1

    .line 222
    const-string v1, "encoding"

    const-string v2, "base64"

    invoke-virtual {v0, v1, v2}, Lorg/json/JSONObject;->optString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;

    move-result-object v0

    invoke-virtual {v2, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v0

    if-eqz v0, :cond_0

    const/4 v0, 0x0

    .line 223
    invoke-static {p0, v0}, Landroid/util/Base64;->decode(Ljava/lang/String;I)[B

    move-result-object p0

    goto :goto_0

    .line 225
    :cond_0
    sget-object v0, Ljava/nio/charset/StandardCharsets;->UTF_8:Ljava/nio/charset/Charset;

    invoke-virtual {p0, v0}, Ljava/lang/String;->getBytes(Ljava/nio/charset/Charset;)[B

    move-result-object p0

    .line 227
    :goto_0
    new-instance v0, Ljava/lang/String;

    sget-object v1, Ljava/nio/charset/StandardCharsets;->UTF_8:Ljava/nio/charset/Charset;

    invoke-direct {v0, p0, v1}, Ljava/lang/String;-><init>([BLjava/nio/charset/Charset;)V

    return-object v0

    .line 219
    :cond_1
    new-instance p0, Ljava/lang/Exception;

    const-string v0, "API kosong"

    invoke-direct {p0, v0}, Ljava/lang/Exception;-><init>(Ljava/lang/String;)V

    throw p0
.end method


# virtual methods
.method protected onCreate(Landroid/os/Bundle;)V
    .locals 11

    .line 87
    invoke-super {p0, p1}, Landroid/app/Activity;->onCreate(Landroid/os/Bundle;)V

    .line 89
    new-instance p1, Landroid/widget/LinearLayout;

    invoke-direct {p1, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    const/4 v0, 0x1

    .line 90
    invoke-virtual {p1, v0}, Landroid/widget/LinearLayout;->setOrientation(I)V

    const v1, -0xf1eeea

    .line 91
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->setBackgroundColor(I)V

    const/16 v1, 0x10

    .line 92
    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v2

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v3

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v4

    invoke-direct {p0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {p1, v2, v3, v4, v1}, Landroid/widget/LinearLayout;->setPadding(IIII)V

    .line 94
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 95
    const-string v2, "Config Otomatis"

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v2, -0xd0b08

    .line 96
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v2, 0x41b00000    # 22.0f

    .line 97
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextSize(F)V

    .line 98
    sget-object v2, Landroid/graphics/Typeface;->DEFAULT_BOLD:Landroid/graphics/Typeface;

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTypeface(Landroid/graphics/Typeface;)V

    .line 99
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 101
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    .line 102
    const-string v2, "Daftar config resmi dari Admin APTunnel. Tap config untuk memasang. Config baru dari admin akan muncul otomatis di layar ini."

    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    const v2, -0x655c51

    .line 103
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    const/high16 v3, 0x41500000    # 13.0f

    .line 104
    invoke-virtual {v1, v3}, Landroid/widget/TextView;->setTextSize(F)V

    const/4 v3, 0x4

    .line 105
    invoke-direct {p0, v3}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v3

    const/16 v4, 0xc

    invoke-direct {p0, v4}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v5

    const/4 v6, 0x0

    invoke-virtual {v1, v6, v3, v6, v5}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 106
    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 108
    new-instance v1, Landroid/widget/Button;

    invoke-direct {v1, p0}, Landroid/widget/Button;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    .line 109
    const-string v3, "Perbarui (cek config baru)"

    invoke-virtual {v1, v3}, Landroid/widget/Button;->setText(Ljava/lang/CharSequence;)V

    .line 110
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    const/4 v3, -0x1

    invoke-virtual {v1, v3}, Landroid/widget/Button;->setTextColor(I)V

    .line 111
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    const/high16 v5, 0x41600000    # 14.0f

    invoke-virtual {v1, v5}, Landroid/widget/Button;->setTextSize(F)V

    .line 112
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    invoke-virtual {v1, v6}, Landroid/widget/Button;->setAllCaps(Z)V

    .line 113
    new-instance v1, Landroid/graphics/drawable/GradientDrawable;

    invoke-direct {v1}, Landroid/graphics/drawable/GradientDrawable;-><init>()V

    const v5, -0xd19401

    .line 114
    invoke-virtual {v1, v5}, Landroid/graphics/drawable/GradientDrawable;->setColor(I)V

    .line 115
    invoke-direct {p0, v4}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v4

    int-to-float v4, v4

    invoke-virtual {v1, v4}, Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V

    .line 116
    iget-object v4, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    invoke-virtual {v4, v1}, Landroid/widget/Button;->setBackground(Landroid/graphics/drawable/Drawable;)V

    .line 117
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    new-instance v4, Lcom/aptunnel/auto/AutoConfigActivity$1;

    invoke-direct {v4, p0}, Lcom/aptunnel/auto/AutoConfigActivity$1;-><init>(Lcom/aptunnel/auto/AutoConfigActivity;)V

    invoke-virtual {v1, v4}, Landroid/widget/Button;->setOnClickListener(Landroid/view/View$OnClickListener;)V

    .line 123
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->refreshButton:Landroid/widget/Button;

    new-instance v4, Landroid/widget/LinearLayout$LayoutParams;

    const/4 v5, -0x2

    .line 124
    invoke-direct {v4, v3, v5}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 123
    invoke-virtual {p1, v1, v4}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 126
    new-instance v1, Landroid/widget/TextView;

    invoke-direct {v1, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    .line 127
    invoke-virtual {v1, v2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 128
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/high16 v4, 0x41400000    # 12.0f

    invoke-virtual {v1, v4}, Landroid/widget/TextView;->setTextSize(F)V

    .line 129
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/16 v7, 0x8

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v8

    invoke-virtual {v1, v6, v8, v6, v6}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 130
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    const/16 v8, 0x11

    invoke-virtual {v1, v8}, Landroid/widget/TextView;->setGravity(I)V

    .line 131
    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->updatedView:Landroid/widget/TextView;

    invoke-virtual {p1, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;)V

    .line 133
    new-instance v1, Landroid/widget/ProgressBar;

    invoke-direct {v1, p0}, Landroid/widget/ProgressBar;-><init>(Landroid/content/Context;)V

    iput-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity;->progress:Landroid/widget/ProgressBar;

    .line 134
    new-instance v9, Landroid/widget/LinearLayout$LayoutParams;

    const/16 v10, 0x1c

    .line 135
    invoke-direct {p0, v10}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-direct {v9, v3, v10}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 134
    invoke-virtual {p1, v1, v9}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 137
    new-instance v1, Landroid/widget/ScrollView;

    invoke-direct {v1, p0}, Landroid/widget/ScrollView;-><init>(Landroid/content/Context;)V

    .line 138
    invoke-virtual {v1, v0}, Landroid/widget/ScrollView;->setVerticalScrollBarEnabled(Z)V

    .line 139
    new-instance v9, Landroid/widget/LinearLayout;

    invoke-direct {v9, p0}, Landroid/widget/LinearLayout;-><init>(Landroid/content/Context;)V

    iput-object v9, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    .line 140
    invoke-virtual {v9, v0}, Landroid/widget/LinearLayout;->setOrientation(I)V

    .line 141
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v9

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v10

    invoke-virtual {v0, v6, v9, v6, v10}, Landroid/widget/LinearLayout;->setPadding(IIII)V

    .line 142
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->listContainer:Landroid/widget/LinearLayout;

    new-instance v9, Landroid/view/ViewGroup$LayoutParams;

    .line 143
    invoke-direct {v9, v3, v5}, Landroid/view/ViewGroup$LayoutParams;-><init>(II)V

    .line 142
    invoke-virtual {v1, v0, v9}, Landroid/widget/ScrollView;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 144
    new-instance v0, Landroid/widget/LinearLayout$LayoutParams;

    const/high16 v9, 0x3f800000    # 1.0f

    .line 145
    invoke-direct {v0, v3, v6, v9}, Landroid/widget/LinearLayout$LayoutParams;-><init>(IIF)V

    .line 144
    invoke-virtual {p1, v1, v0}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 147
    new-instance v0, Landroid/widget/TextView;

    invoke-direct {v0, p0}, Landroid/widget/TextView;-><init>(Landroid/content/Context;)V

    iput-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    .line 148
    invoke-virtual {v0, v2}, Landroid/widget/TextView;->setTextColor(I)V

    .line 149
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {v0, v4}, Landroid/widget/TextView;->setTextSize(F)V

    .line 150
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-direct {p0, v7}, Lcom/aptunnel/auto/AutoConfigActivity;->dp(I)I

    move-result v1

    invoke-virtual {v0, v6, v1, v6, v6}, Landroid/widget/TextView;->setPadding(IIII)V

    .line 151
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    invoke-virtual {v0, v8}, Landroid/widget/TextView;->setGravity(I)V

    .line 152
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;

    new-instance v1, Landroid/widget/LinearLayout$LayoutParams;

    .line 153
    invoke-direct {v1, v3, v5}, Landroid/widget/LinearLayout$LayoutParams;-><init>(II)V

    .line 152
    invoke-virtual {p1, v0, v1}, Landroid/widget/LinearLayout;->addView(Landroid/view/View;Landroid/view/ViewGroup$LayoutParams;)V

    .line 155
    invoke-virtual {p0, p1}, Lcom/aptunnel/auto/AutoConfigActivity;->setContentView(Landroid/view/View;)V

    .line 157
    invoke-direct {p0}, Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V

    return-void
.end method
