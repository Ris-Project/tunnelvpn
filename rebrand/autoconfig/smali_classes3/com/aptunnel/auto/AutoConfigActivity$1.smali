.class Lcom/aptunnel/auto/AutoConfigActivity$1;
.super Ljava/lang/Object;
.source "AutoConfigActivity.java"

# interfaces
.implements Landroid/view/View$OnClickListener;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/aptunnel/auto/AutoConfigActivity;->onCreate(Landroid/os/Bundle;)V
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

    .line 105
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$1;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public onClick(Landroid/view/View;)V
    .registers 2

    .line 108
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$1;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    # invokes: Lcom/aptunnel/auto/AutoConfigActivity;->fetchList()V
    invoke-static {p1}, Lcom/aptunnel/auto/AutoConfigActivity;->access$000(Lcom/aptunnel/auto/AutoConfigActivity;)V

    return-void
.end method
