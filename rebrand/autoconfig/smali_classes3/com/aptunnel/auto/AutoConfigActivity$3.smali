.class Lcom/aptunnel/auto/AutoConfigActivity$3;
.super Ljava/lang/Object;
.source "AutoConfigActivity.java"

# interfaces
.implements Landroid/view/View$OnClickListener;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/aptunnel/auto/AutoConfigActivity;->buildRow(Lcom/aptunnel/auto/AutoConfigActivity$Item;Z)Landroid/view/View;
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic this$0:Lcom/aptunnel/auto/AutoConfigActivity;

.field final synthetic val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;


# direct methods
.method constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    .registers 3
    .annotation system Ldalvik/annotation/MethodParameters;
        accessFlags = {
            0x8010,
            0x1010
        }
        names = {
            null,
            null
        }
    .end annotation

    .annotation system Ldalvik/annotation/Signature;
        value = {
            "()V"
        }
    .end annotation

    .line 352
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    iput-object p2, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public onClick(Landroid/view/View;)V
    .registers 3

    .line 355
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;

    # invokes: Lcom/aptunnel/auto/AutoConfigActivity;->openConfig(Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    invoke-static {p1, v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$700(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    return-void
.end method
