package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Le port {@link ConsignesExigeantDeuxIntervenants} (ADR-0055) implanté sur les consignes de la fiche usager : une
 * consigne non retirée l'est si sa catégorie porte l'attribut
 * {@link ReferentielsDeLaFiche#ATTRIBUT_EXIGE_DEUX_INTERVENANTS} — jamais selon le code de la valeur.
 *
 * <p>Un contrôle de sécurité, non un affichage : il vaut même pour qui ne peut pas lire les consignes, à qui la
 * consigne se dit par sa seule catégorie. Le texte est ramené sur une ligne : le conflit accepté le conserve tel
 * quel, une consigne par ligne.
 */
public class ConsignesExigeantDeuxIntervenantsDeLaFiche implements ConsignesExigeantDeuxIntervenants {

    private final DepotConsignesDeSecurite consignes;
    private final ConsulterLesReferentiels referentiels;

    public ConsignesExigeantDeuxIntervenantsDeLaFiche(DepotConsignesDeSecurite consignes,
                                                      ConsulterLesReferentiels referentiels) {
        this.consignes = consignes;
        this.referentiels = referentiels;
    }

    @Override
    public Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> de(ContexteAutorisation contexte,
                                                                             Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return Map.of();
        }
        Map<IdentifiantValeur, String> categories = referentiels.referentiel(contexte.etablissement(),
                        ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE).valeurs().stream()
                .filter(valeur -> valeur.attributVrai(ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS))
                .collect(Collectors.toMap(ValeurDeReferentiel::id, valeur -> valeur.libelles().francais()));
        if (categories.isEmpty()) {
            return Map.of();
        }
        boolean lisibles = contexte.possedePermission(ConsignesEnVigueurDeLaFiche.CONSULTER, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE);
        Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> resultat = new HashMap<>();
        for (IdentifiantUsager usager : usagers) {
            List<ConsigneExigeantDeuxIntervenants> siennes = consignes.deLUsager(contexte, usager).stream()
                    .filter(consigne -> !consigne.estRetiree() && categories.containsKey(consigne.categorie()))
                    .map(consigne -> new ConsigneExigeantDeuxIntervenants(
                            enClair(categories.get(consigne.categorie()), consigne, lisibles), consigne.debut(),
                            consigne.fin()))
                    .toList();
            if (!siennes.isEmpty()) {
                resultat.put(usager, siennes);
            }
        }
        return Map.copyOf(resultat);
    }

    private static String enClair(String categorie, ConsigneDeSecurite consigne, boolean lisible) {
        return lisible ? categorie + " : " + consigne.texte().strip().replaceAll("\\s+", " ") : categorie;
    }
}
