package dev.kamionki.lostandFound;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;

public class DeathManager {

    private final Map<UUID, DeathRecord> deaths = new HashMap<>();
    public void recordDeath(UUID playerId, DeathRecord record) {
        deaths.put(playerId, record);
    }
    public Optional<DeathRecord> getDeath(UUID playerId) {
        return Optional.ofNullable(deaths.get(playerId));
    }
    public void removeDeath(UUID playerId) {
        deaths.remove(playerId);
    }
}
