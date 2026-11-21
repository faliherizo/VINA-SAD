package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Le port {@link ConsignesEnVigueur} (ADR-0051) implanté sur la lecture en lot de la fiche usager
 * ({@link GererLesConsignesDeSecurite#enVigueurPour}, ADR-0026) : mêmes consignes, même jour de l'établissement,
 * même droit. L'agenda et le suivi des interventions ne lisent ainsi aucune consigne table à table.
 *
 * <p>Une personne qui ne peut pas lire les consignes voit sa vue sans elles, plutôt qu'une vue refusée : son
 * agenda reste le sien, et la consigne ne lui est pas révélée.
 */
public class ConsignesEnVigueurDeLaFiche implements ConsignesEnVigueur {

    static final String CONSULTER = "usager.consignes.consulter";

    private final GererLesConsignesDeSecurite consignes;

    public ConsignesEnVigueurDeLaFiche(GererLesConsignesDeSecurite consignes) {
        this.consignes = consignes;
    }

    @Override
    public Map<IdentifiantUsager, List<ConsigneSignalee>> de(ContexteAutorisation contexte,
                                                             Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty() || !contexte.possedePermission(CONSULTER, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE)) {
            return Map.of();
        }
        return consignes.enVigueurPour(contexte, usagers).entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entree -> entree.getValue().stream()
                        .map(vue -> new ConsigneSignalee(vue.categorie().libelle(), vue.texte())).toList()));
    }
}
