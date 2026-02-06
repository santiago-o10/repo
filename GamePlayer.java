
// Clase que representa al jugador y sus stats
public class GamePlayer {
    private final String name;      // Nombre del jugador
    private final String character; // Tipo de personaje
    private final int maxHp;        // Vida máxima
    private int hp;                 // Vida actual
    private final int damage;       // Daño base por ataque

    // Constructor: asigna stats según el personaje (switch expression)
    public GamePlayer(String name, String character) {
        this.name = name;
        this.character = character.toLowerCase();

        switch (this.character) {
            case "caballero" -> { this.maxHp = 150; this.damage = 20; }
            case "mago"      -> { this.maxHp = 100; this.damage = 10; }
            case "vampiro"   -> { this.maxHp = 120; this.damage = 15; }
            default          -> { this.maxHp = 100; this.damage = 10; }
        }
        this.hp = this.maxHp; // vida inicial = vida máxima
    }

    // Getters y operaciones sobre HP
    public String getName() { return name; }
    public String getCharacter() { return character; }
    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public int getDamage() { return damage; }

    // Curar sin exceder maxHp
    public void heal(int amount) { hp = Math.min(maxHp, hp + amount); }

    // Recibir daño
    public void takeDamage(int amount) { hp -= amount; }

    // Comprobar si sigue vivo
    public boolean isAlive() { return hp > 0; }
}
