package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée d'ingestion des mesures, quel que soit le canal : passerelle cellulaire,
 * application mobile de l'usager, saisie assistée en RI ou RPA, relais téléphonique, report de
 * carnet.
 *
 * <p>Le lot accepté peut contenir des mesures anciennes : une passerelle qui revient en ligne après
 * trois jours de coupure retransmet tout son tampon d'un coup. Chaque mesure porte son heure de
 * prise réelle, et c'est cette heure qui gouverne le rapprochement et l'évaluation des seuils.
 */
@RestController
@RequestMapping("/api/ingestion")
@Validated
public class IngestionController {

    private final EnregistrerMesureRecue enregistrerMesureRecue;

    public IngestionController(EnregistrerMesureRecue enregistrerMesureRecue) {
        this.enregistrerMesureRecue = enregistrerMesureRecue;
    }

    /**
     * Mesure entrante.
     *
     * <p>La validation est déclarative et appliquée à la frontière : une charge malformée est
     * refusée avant d'atteindre le domaine, avec un message par champ. C'est la première barrière
     * — le domaine revalide ensuite ses propres invariantes, qu'aucune annotation ne saurait
     * exprimer (unité cohérente avec le paramètre, réception jamais antérieure à la prise).
     */
    public record MesureEntrante(
            @NotNull(message = "L'usager est obligatoire.")
            UUID usager,

            @NotNull(message = "Le paramètre mesuré est obligatoire.")
            Parametre parametre,

            @NotNull(message = "La valeur est obligatoire.")
            @Positive(message = "Une mesure physiologique est toujours strictement positive.")
            BigDecimal valeur,

            @NotNull(message = "L'heure de prise est obligatoire.")
            @PastOrPresent(message = "Une mesure ne peut pas porter une heure de prise dans le futur.")
            Instant priseA,

            @Size(max = 64, message = "Le numéro de série ne peut pas dépasser 64 caractères.")
            String numeroSerieAppareil,

            @NotNull(message = "Le mode de collecte est obligatoire.")
            ModeCollecte modeCollecte) {
    }

    public record ResultatIngestion(
            UUID identifiantMesure,
            String statutOccurrence,
            int alertesGenerees,
            long delaiTransmissionSecondes) {
    }

    @PostMapping("/mesures")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public List<ResultatIngestion> ingerer(
            @RequestBody
            @NotEmpty(message = "Le lot transmis ne contient aucune mesure.")
            @Size(max = 500, message = "Un lot ne peut pas dépasser 500 mesures.")
            List<@Valid MesureEntrante> lot) {
        return lot.stream().map(this::traiter).toList();
    }

    private ResultatIngestion traiter(MesureEntrante entrante) {
        var commande = new EnregistrerMesureRecue.Commande(
                new IdentifiantUsager(entrante.usager()),
                entrante.parametre(),
                entrante.valeur(),
                entrante.priseA(),
                entrante.numeroSerieAppareil(),
                entrante.modeCollecte());

        var resultat = enregistrerMesureRecue.executer(commande);

        return new ResultatIngestion(
                resultat.identifiantMesure(),
                resultat.statutOccurrence().map(Enum::name).orElse("HORS_OCCURRENCE"),
                resultat.alertesGenerees().size(),
                resultat.delaiDeTransmission().getSeconds());
    }
}
