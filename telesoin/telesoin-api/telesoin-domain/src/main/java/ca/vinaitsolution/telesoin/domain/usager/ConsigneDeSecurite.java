package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Une consigne ou intervention requise pour une prestation sécuritaire (critère 3.5 du Devis) : un
 * chien à attacher avant d'entrer, un escalier sans rampe, une visite à faire à deux.
 *
 * <p>Elle vaut pour une période : à partir d'une date, et jusqu'à une autre si on la connaît. Elle ne
 * se supprime pas, elle se <strong>retire</strong>, avec son motif : une consigne disparue sans trace
 * laisserait croire, après un incident, qu'elle n'a jamais été donnée. Une consigne retirée ne revient
 * pas; si le risque réapparaît, on en consigne une nouvelle.
 *
 * <p>C'est la lecture des consignes <em>en vigueur</em> qui sert : le bandeau de la fiche et du dossier
 * aujourd'hui, l'agenda, la route et l'application mobile demain.
 *
 * @param categorie catégorie (référentiel {@code categorie-de-consigne-de-securite})
 * @param fin       dernier jour de validité, si elle est connue
 */
public record ConsigneDeSecurite(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                 IdentifiantValeur categorie, String texte, LocalDate debut, Optional<LocalDate> fin,
                                 String auteur, Instant consigneeA, Optional<Retrait> retrait) {

    /** Le retrait d'une consigne : qui, quand, pourquoi. */
    public record Retrait(String par, Instant le, String motif) {

        public Retrait {
            if (le == null) {
                throw new RegleMetierViolee("refus.domaine.usager.retrait-date", "Un retrait est daté.");
            }
            par = SaisieDeFiche.exige(par, 128, "L'auteur du retrait");
            motif = SaisieDeFiche.exige(motif, 500, "Le motif du retrait");
        }
    }

    public ConsigneDeSecurite {
        if (identifiant == null || usager == null || etablissement == null || consigneeA == null) {
            throw new RegleMetierViolee("refus.domaine.usager.consigne-nomme-son-usager-son-etablissement-son",
                    "Une consigne nomme son usager, son établissement et son instant.");
        }
        if (categorie == null || debut == null) {
            throw new RegleMetierViolee("refus.domaine.usager.consigne-precise-sa-categorie-date-partir",
                    "Une consigne précise sa catégorie et la date à partir de laquelle elle vaut.");
        }
        texte = SaisieDeFiche.exige(texte, 1000, "Le texte de la consigne");
        auteur = SaisieDeFiche.exige(auteur, 128, "L'auteur de la consigne");
        fin = fin == null ? Optional.empty() : fin;
        retrait = retrait == null ? Optional.empty() : retrait;
        if (fin.filter(dernierJour -> dernierJour.isBefore(debut)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.usager.fin-validite-consigne-precede-son-debut",
                    "La fin de validité d'une consigne ne précède pas son début.");
        }
    }

    /** Retire la consigne; une consigne déjà retirée ne se retire pas deux fois. */
    public ConsigneDeSecurite retirer(String motif, String par, Instant le) {
        if (estRetiree()) {
            throw new RegleMetierViolee("refus.domaine.usager.consigne-deja-retiree",
                    "Cette consigne est déjà retirée.");
        }
        return new ConsigneDeSecurite(identifiant, usager, etablissement, categorie, texte, debut, fin, auteur,
                consigneeA, Optional.of(new Retrait(par, le, motif)));
    }

    public boolean estRetiree() {
        return retrait.isPresent();
    }

    /** Vraie ce jour-là : non retirée, commencée, et pas encore échue. */
    public boolean estEnVigueurLe(LocalDate jour) {
        return !estRetiree() && !jour.isBefore(debut) && fin.map(dernierJour -> !jour.isAfter(dernierJour)).orElse(true);
    }
}
