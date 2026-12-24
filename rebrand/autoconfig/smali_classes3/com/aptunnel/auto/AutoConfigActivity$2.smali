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
    .registers 2
    .annotation system Ldalvik/annotation/MethodParameters;
        accessFlags = {
            0x8010
        }
        names = {
            null
        }
    .end annotation

    .line 158
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public run()V
    .registers 9

    const/4 v0, 0x0

    .line 164
    :try_start_1
    const-string v1, "https://raw.githubusercontent.com/Ris-Project/tunnelvpn/main/configs/configs.json"

    # invokes: Lcom/aptunnel/auto/AutoConfigActivity;->httpGet(Ljava/lang/String;)Ljava/lang/String;
    invoke-static {v1}, Lcom/aptunnel/auto/AutoConfigActivity;->access$100(Ljava/lang/String;)Ljava/lang/String;

    move-result-object v1
    :try_end_7
    .catchall {:try_start_1 .. :try_end_7} :catchall_a

    move-object v4, v0

    move-object v5, v1

    goto :goto_20

    :catchall_a
    move-exception v1

    .line 166
    invoke-virtual {v1}, Ljava/lang/Throwable;->getMessage()Ljava/lang/String;

    move-result-object v2

    if-nez v2, :cond_1a

    invoke-virtual {v1}, Ljava/lang/Object;->getClass()Ljava/lang/Class;

    move-result-object v1

    invoke-virtual {v1}, Ljava/lang/Class;->getSimpleName()Ljava/lang/String;

    move-result-object v1

    goto :goto_1e

    :cond_1a
    invoke-virtual {v1}, Ljava/lang/Throwable;->getMessage()Ljava/lang/String;

    move-result-object v1

    :goto_1e
    move-object v5, v0

    move-object v4, v1

    .line 170
    :goto_20
    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v6

    .line 171
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    # getter for: Lcom/aptunnel/auto/AutoConfigActivity;->main:Landroid/os/Handler;
    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$500(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/os/Handler;

    move-result-object v0

    new-instance v1, Lcom/aptunnel/auto/AutoConfigActivity$2$1;

    move-object v2, v1

    move-object v3, p0

    invoke-direct/range {v2 .. v7}, Lcom/aptunnel/auto/AutoConfigActivity$2$1;-><init>(Lcom/aptunnel/auto/AutoConfigActivity$2;Ljava/lang/String;Ljava/lang/String;J)V

    invoke-virtual {v0, v1}, Landroid/os/Handler;->post(Ljava/lang/Runnable;)Z

    return-void
.end method
