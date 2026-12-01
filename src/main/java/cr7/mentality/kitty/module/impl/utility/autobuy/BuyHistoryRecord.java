package cr7.mentality.kitty.module.impl.utility.autobuy;

public class BuyHistoryRecord {
    private final String itemName;
    private final long price;
    private final long time;
    private final boolean sold;

    public BuyHistoryRecord(String itemName, long price, boolean sold) {
        this.itemName = itemName;
        this.price = price;
        this.time = System.currentTimeMillis();
        this.sold = sold;
    }

    public String getItemName() { return itemName; }
    public long getPrice() { return price; }
    public long getTime() { return time; }
    public boolean isSold() { return sold; }
}