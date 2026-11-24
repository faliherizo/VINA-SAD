package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.donnees.AccuserReceptionDeFinDeContrat;
import ca.vinaitsolution.telesoin.application.donnees.VueFinDeContrat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S05 — l'organisme accuse réception de son paquet de fin de contrat, sans session.
 *
 * <p>Seule adresse d'écriture ouverte sans authentification hors de la porte de connexion, et pour
 * une raison qui tient au cycle de vie : l'établissement est en clôture, ses sessions ont cessé. La
 * preuve exigée est l'empreinte SHA-256 de l'archive reçue (voir {@link AccuserReceptionDeFinDeContrat});
 * les longueurs sont bornées ici, avant tout travail.
 */
@RestController
@RequestMapping("/api/fin-de-contrat/accuse-de-reception")
public class AccuseDeFinDeContratController {

    private final AccuserReceptionDeFinDeContrat accuser;

    public AccuseDeFinDeContratController(AccuserReceptionDeFinDeContrat accuser) {
        this.accuser = accuser;
    }

    public record DemandeDAccuse(
            @Size(max = 32, message = "Le code de l'établissement tient en 32 caractères au plus.") String etablissement,
            @Size(max = 80, message = "L'empreinte SHA-256 compte 64 caractères hexadécimaux.") String empreinte,
            @Size(max = 128, message = "Le nom tient en 128 caractères au plus.") String signataire,
            @Size(max = 128, message = "La fonction tient en 128 caractères au plus.") String fonction) {
    }

    @PostMapping
    @HorsCloisonnement(MotifDeContournement.FIN_DE_CONTRAT)
    @ResponseStatus(HttpStatus.CREATED)
    public VueFinDeContrat.VueAccuse accuser(@Valid @RequestBody DemandeDAccuse demande) {
        return accuser.accuser(new AccuserReceptionDeFinDeContrat.Accuse(demande.etablissement(),
                demande.empreinte(), demande.signataire(), demande.fonction()));
    }
}
