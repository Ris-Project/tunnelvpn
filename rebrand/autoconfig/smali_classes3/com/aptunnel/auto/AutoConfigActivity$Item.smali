.class final Lcom/aptunnel/auto/AutoConfigActivity$Item;
.super Ljava/lang/Object;
.source "AutoConfigActivity.java"


# annotations
.annotation system Ldalvik/annotation/EnclosingClass;
    value = Lcom/aptunnel/auto/AutoConfigActivity;
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x1a
    name = "Item"
.end annotation


# instance fields
.field date:Ljava/lang/String;

.field link:Ljava/lang/String;

.field name:Ljava/lang/String;

.field note:Ljava/lang/String;


# direct methods
.method private constructor <init>()V
    .registers 1

    .line 66
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method synthetic constructor <init>(Lcom/aptunnel/auto/AutoConfigActivity$1;)V
    .registers 2

    .line 66
    invoke-direct {p0}, Lcom/aptunnel/auto/AutoConfigActivity$Item;-><init>()V

    return-void
.end method
