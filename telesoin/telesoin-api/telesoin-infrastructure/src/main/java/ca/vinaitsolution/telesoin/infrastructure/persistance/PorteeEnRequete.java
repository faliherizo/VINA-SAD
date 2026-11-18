package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Une portée de lecture (FONC-T01) traduite en paramètres de requête : un drapeau et une
 * collection d'équipes, jamais vide.
 *
 * <p>Jamais vide parce qu'une clause « in » sur une collection vide est refusée par certains moteurs;
 * une personne membre d'aucune équipe active reçoit donc un identifiant neutre, qu'aucune équipe ne
 * porte — elle ne voit rien, ce qui est exactement sa portée.
 */
record PorteeEnRequete(boolean limitee, Set<UUID> equipes) {

    private static final UUID AUCUNE_EQUIPE = UUID.fromString("00000000-0000-0000-0000-000000000000");

    static PorteeEnRequete de(PorteeDeLecture portee) {
        Set<UUID> equipes = portee.equipes().stream().map(IdentifiantEquipe::valeur).collect(Collectors.toSet());
        return new PorteeEnRequete(portee.limiteeAuxEquipes(), equipes.isEmpty() ? Set.of(AUCUNE_EQUIPE) : equipes);
    }
}
