.class Lcom/aptunnel/auto/AutoConfigActivity$2;
.super Ljava/lang/Object;
.source "AutoConfigActivity.java"

# interfaces
.implements Ljava/lang/Runnable;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic this$0:Lcom/aptunnel/auto/AutoConfigActivity;


# direct methods
.method constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity;)V
    .locals 0

    .line 170
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method static synthetic access$0(Lcom/aptunnel/auto/AutoConfigActivity$2;)Lcom/aptunnel/auto/AutoConfigActivity;
    .locals 0

    .line 170
    iget-object p0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    return-object p0
.end method


# virtual methods
.method public run()V
    .locals 11

    .line 176
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v4

    const/4 v0, 0x0

    const/4 v1, 0x0

    move-object v2, v0

    const/4 v3, 0x0

    .line 177
    :goto_0
    invoke-static {}, Lcom/aptunnel/auto/AutoConfigActivity;->access$1()[[Ljava/lang/String;

    move-result-object v6

    array-length v6, v6

    if-lt v3, v6, :cond_0

    move-object v3, v0

    const/4 v6, 0x0

    goto :goto_1

    .line 179
    :cond_0
    :try_start_0
    new-instance v6, Ljava/lang/StringBuilder;

    invoke-static {}, Lcom/aptunnel/auto/AutoConfigActivity;->access$1()[[Ljava/lang/String;

    move-result-object v7

    aget-object v7, v7, v3

    aget-object v7, v7, v1

    invoke-static {v7}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;

    move-result-object v7

    invoke-direct {v6, v7}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-virtual {v6, v4, v5}, Ljava/lang/StringBuilder;->append(J)Ljava/lang/StringBuilder;

    move-result-object v6

    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v6

    invoke-static {v6}, Lcom/aptunnel/auto/AutoConfigActivity;->access$2(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6

    .line 180
    const-string v7, "api"

    invoke-static {}, Lcom/aptunnel/auto/AutoConfigActivity;->access$1()[[Ljava/lang/String;

    move-result-object v8

    aget-object v8, v8, v3

    const/4 v9, 0x1

    aget-object v8, v8, v9

    invoke-virtual {v7, v8}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v7

    if-eqz v7, :cond_1

    .line 181
    invoke-static {v6}, Lcom/aptunnel/auto/AutoConfigActivity;->access$3(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v6
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    :cond_1
    add-int/2addr v3, v9

    move-object v10, v6

    move v6, v3

    move-object v3, v10

    .line 193
    :goto_1
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$4(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/os/Handler;

    move-result-object v7

    new-instance v8, Lcom/aptunnel/auto/AutoConfigActivity$2$1;

    move-object v0, v8

    move-object v1, p0

    invoke-direct/range {v0 .. v6}, Lcom/aptunnel/auto/AutoConfigActivity$2$1;-><init>(Lcom/aptunnel/auto/AutoConfigActivity$2;Ljava/lang/String;Ljava/lang/String;JI)V

    invoke-virtual {v7, v8}, Landroid/os/Handler;->post(Ljava/lang/Runnable;)Z

    return-void

    :catchall_0
    move-exception v2

    .line 187
    invoke-virtual {v2}, Ljava/lang/Throwable;->getMessage()Ljava/lang/String;

    move-result-object v6

    if-nez v6, :cond_2

    invoke-virtual {v2}, Ljava/lang/Object;->getClass()Ljava/lang/Class;

    move-result-object v2

    invoke-virtual {v2}, Ljava/lang/Class;->getSimpleName()Ljava/lang/String;

    move-result-object v2

    goto :goto_2

    :cond_2
    invoke-virtual {v2}, Ljava/lang/Throwable;->getMessage()Ljava/lang/String;

    move-result-object v2

    :goto_2
    add-int/lit8 v3, v3, 0x1

    goto :goto_0
.end method
