package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Double en mémoire de la billetterie du soutien (ADR-0105), soumis au même contrat que la billetterie JDBC. */
public class BilletterieEnMemoire implements Billetterie, SuiviDesBillets {

    private final Map<Integer, Integer> compteurs = new HashMap<>();
    private final Map<UUID, BilletDeSoutien> billets = new LinkedHashMap<>();

    @Override
    public synchronized NumeroDeReference reserverUnNumero(int annee) {
        return NumeroDeReference.de(annee, compteurs.merge(annee, 1, Integer::sum));
    }

    @Override
    public synchronized void ouvrir(BilletDeSoutien billet) {
        if (billets.containsKey(billet.identifiant()) || billets.values().stream()
                .anyMatch(existant -> existant.numero().equals(billet.numero()))) {
            throw new RegleMetierViolee("Demande ou numéro déjà consigné.");
        }
        billets.put(billet.identifiant(), billet);
    }

    @Override
    public synchronized void consigner(BilletDeSoutien billet) {
        BilletDeSoutien connu = billets.get(billet.identifiant());
        if (connu == null) {
            throw new RegleMetierViolee("Demande inconnue.");
        }
        boolean dejaConsigne = connu.evenements().stream()
                .anyMatch(evenement -> evenement.identifiant().equals(billet.dernier().identifiant()));
        if (dejaConsigne) {
            return;
        }
        if (billet.evenements().size() != connu.evenements().size() + 1) {
            throw new RegleMetierViolee("La demande a changé depuis sa lecture.");
        }
        billets.put(billet.identifiant(), billet);
    }

    @Override
    public synchronized Optional<BilletDeSoutien> billet(UUID identifiant) {
        return Optional.ofNullable(billets.get(identifiant));
    }

    @Override
    public synchronized List<BilletDeSoutien> ouvertesPourLAlerte(EmpreinteDAlerte empreinte) {
        return selon(billet -> billet.incident().filter(origine -> origine.empreinte().equals(empreinte))
                .isPresent());
    }

    @Override
    public synchronized List<BilletDeSoutien> de(IdentifiantEtablissement etablissement) {
        return selon(billet -> billet.etablissement().filter(etablissement::equals).isPresent());
    }

    @Override
    public synchronized List<BilletDeSoutien> nonFermees() {
        return selon(billet -> billet.etat() != EtatDuBillet.FERME);
    }

    @Override
    public synchronized List<BilletDeSoutien> ouvertesPendant(FenetreTemporelle periode) {
        return selon(billet -> periode.contient(billet.ouvertA()));
    }

    private List<BilletDeSoutien> selon(Predicate<BilletDeSoutien> filtre) {
        return billets.values().stream().filter(filtre)
                .sorted(Comparator.comparing(BilletDeSoutien::ouvertA).reversed()).toList();
    }
}
