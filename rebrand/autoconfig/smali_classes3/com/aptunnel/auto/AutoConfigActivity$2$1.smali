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

.field private final synthetic val$at:J

.field private final synthetic val$fBody:Ljava/lang/String;

.field private final synthetic val$fErr:Ljava/lang/String;

.field private final synthetic val$fMirror:I


# direct methods
.method constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity$2;Ljava/lang/String;Ljava/lang/String;JI)V
    .locals 0

    .line 193
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    iput-object p2, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fErr:Ljava/lang/String;

    iput-object p3, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fBody:Ljava/lang/String;

    iput-wide p4, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$at:J

    iput p6, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fMirror:I

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public run()V
    .locals 5

    .line 196
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity$2;->access$0(Lcom/aptunnel/auto/AutoConfigActivity$2;)Lcom/aptunnel/auto/AutoConfigActivity;

    move-result-object v0

    const/4 v1, 0x0

    invoke-static {v0, v1}, Lcom/aptunnel/auto/AutoConfigActivity;->access$5(Lcom/aptunnel/auto/AutoConfigActivity;Z)V

    .line 197
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fErr:Ljava/lang/String;

    if-eqz v0, :cond_0

    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fBody:Ljava/lang/String;

    if-nez v0, :cond_0

    .line 198
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity$2;->access$0(Lcom/aptunnel/auto/AutoConfigActivity$2;)Lcom/aptunnel/auto/AutoConfigActivity;

    move-result-object v0

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$6(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;

    move-result-object v0

    new-instance v1, Ljava/lang/StringBuilder;

    const-string v2, "Gagal mengambil daftar ("

    invoke-direct {v1, v2}, Ljava/lang/StringBuilder;-><init>(Ljava/lang/String;)V

    invoke-static {}, Lcom/aptunnel/auto/AutoConfigActivity;->access$1()[[Ljava/lang/String;

    move-result-object v2

    array-length v2, v2

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v1

    .line 199
    const-string v2, " sumber dicoba). Cek koneksi internet; jika VPN/tunnel sedang aktif coba matikan sementara lalu tap Perbarui."

    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v1

    .line 200
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v1

    .line 198
    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    return-void

    .line 204
    :cond_0
    :try_start_0
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity$2;->access$0(Lcom/aptunnel/auto/AutoConfigActivity$2;)Lcom/aptunnel/auto/AutoConfigActivity;

    move-result-object v0

    iget-object v1, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fBody:Ljava/lang/String;

    iget-wide v2, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$at:J

    iget v4, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->val$fMirror:I

    invoke-static {v0, v1, v2, v3, v4}, Lcom/aptunnel/auto/AutoConfigActivity;->access$7(Lcom/aptunnel/auto/AutoConfigActivity;Ljava/lang/String;JI)V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    goto :goto_0

    .line 206
    :catchall_0
    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$2$1;->this$1:Lcom/aptunnel/auto/AutoConfigActivity$2;

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity$2;->access$0(Lcom/aptunnel/auto/AutoConfigActivity$2;)Lcom/aptunnel/auto/AutoConfigActivity;

    move-result-object v0

    invoke-static {v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$6(Lcom/aptunnel/auto/AutoConfigActivity;)Landroid/widget/TextView;

    move-result-object v0

    const-string v1, "Format daftar config tidak valid (hubungi admin)."

    invoke-virtual {v0, v1}, Landroid/widget/TextView;->setText(Ljava/lang/CharSequence;)V

    :goto_0
    return-void
.end method
