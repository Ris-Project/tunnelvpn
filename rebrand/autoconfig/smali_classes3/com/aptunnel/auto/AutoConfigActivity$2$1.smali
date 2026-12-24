.class Lcom/aptunnel/auto/AutoConfigActivity$2$1;
.super Ljava/lang/Object;
.source "AutoConfigActivity.java"

# interfaces
.implements Ljava/lang/Runnable;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/aptunnel/auto/AutoConfigActivity$2;->run()V
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

.field final synthetic val$at:J

.field final synthetic val$fBody:Ljava/lang/String;

.field final synthetic val$fErr:Ljava/lang/String;


# direct methods
.method constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity$2;Ljava/lang/String;Ljava/lang/String;J)V
    .registers 6
    .annotation system Ldalvik/annotation/MethodParameters;
        accessFlags = {
            0x8010,
            0x1010,
            0x1010,
            0x1010
        }
        names = {
            null,
            null,
            null,
            null
        }
    .end annotation

    .annotation system Ldalvik/annotation/Signature;
        value = {
            "()V"
        }
    .end annotation

    .line 171
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iput-object p2, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fErr:Ljava/lang/String;

    iput-object p3, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fBody:Ljava/lang/String;

    iput-wide p4, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$at:J

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public run()V
    .registers 5

    .line 174
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iget-object v0, v0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    const/4 v1, 0x0

    # invokes: Lcom/aptunnel/auto/AutoConfigActivity;->setBusy(Z)V
    invoke-static {v0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->access$200(Lcom/aptunnel/auto/AutoConfigActivity;Z)V

    .line 175
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fErr:Ljava/lang/String;

    if-eqz v0, :cond_2f

    .line 176
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iget-object v0, v0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    # getter for: Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;
    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$300(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;

    move-result-object v0

    new-instance v1, Ljava/lang/StringBuilder;

    const-string v2, "Gagal mengambil daftar: "

    invoke-direct {v1, v2}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    iget-object v2, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fErr:Ljava/lang/String;

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    const-string v2, ". Cek koneksi internet lalu tap Perbarui."

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v1

    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    return-void

    .line 181
    :cond_2f
    :try_start_2f
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iget-object v0, v0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fBody:Ljava/lang/String;

    iget-wide v2, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$at:J

    # invokes: Lcom/aptunnel/auto/AutoConfigActivity;->render(Ljava/lang/String;J)V
    invoke-static {v0, v1, v2, v3}, Lcom/aptunnel/auto/AutoConfigActivity;->access$400(Lcom/aptunnel/auto/AutoConfigActivity;Ljava/lang/String;J)V
    :try_end_3a
    .catchall {:try_start_2f .. :try_end_3a} :catchall_3b

    goto :goto_48

    .line 183
    :catchall_3b
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iget-object v0, v0, Lcom/aptunnel/auto/AutoConfigActivity$2;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    # getter for: Lcom/aptunnel/auto/AutoConfigActivity;->statusView:Landroid/widget/TextView;
    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$300(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;

    move-result-object v0

    const-string v1, "Format daftar config tidak valid (hubungi admin)."

    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    :goto_48
    return-void
.end method
