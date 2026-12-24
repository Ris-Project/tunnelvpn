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

.field private final synthetic val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;


# direct methods
.method constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V
    .locals 0

    .line 394
    iput-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    iput-object p2, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public onClick(Landroid/view/View;)V
    .locals 1

    .line 397
    iget-object p1, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->this$0:Lcom/aptunnel/auto/AutoConfigActivity;

    iget-object v0, p0, Lcom/aptunnel/auto/AutoConfigActivity$3;->val$it:Lcom/aptunnel/auto/AutoConfigActivity$Item;

    invoke-static {p1, v0}, Lcom/aptunnel/auto/AutoConfigActivity;->access$8(Lcom/aptunnel/auto/AutoConfigActivity;Lcom/aptunnel/auto/AutoConfigActivity$Item;)V

    return-void
.end method
