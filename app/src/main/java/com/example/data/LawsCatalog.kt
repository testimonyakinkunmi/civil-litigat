package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri

data class EssentialLawItem(
    val id: String,
    val title: String,
    val citation: String,
    val courseCategory: String, // civil, corporate, property, ethics, criminal
    val portalName: String,
    val summary: String,
    val portalUrl: String
)

object LawsCatalog {

    val essentialLaws: List<EssentialLawItem> = listOf(
        EssentialLawItem(
            id = "cfrn_1999",
            title = "Constitution of the Federal Republic of Nigeria 1999",
            citation = "Cap. C23 LFN 2004 (as altered)",
            courseCategory = "civil",
            portalName = "PLAC Official Consolidated Text",
            summary = "Supreme law of Nigeria establishing court jurisdiction (ss. 230–285), fundamental rights (Chapter IV), and federal legislative powers.",
            portalUrl = "https://placng.org/i/wp-content/uploads/2023/04/Constitution-of-the-Federal-Republic-of-Nigeria-1999-1.pdf"
        ),
        EssentialLawItem(
            id = "cama_2020",
            title = "Companies and Allied Matters Act (CAMA) 2020",
            citation = "Act No. 3 of 2020",
            courseCategory = "corporate",
            portalName = "NIPC Official Legislation Portal",
            summary = "Primary statute governing incorporation, corporate governance, LLPs, business names, insolvency, and Incorporated Trustees.",
            portalUrl = "https://nipc.gov.ng/"
        ),
        EssentialLawItem(
            id = "acja_2015",
            title = "Administration of Criminal Justice Act (ACJA) 2015",
            citation = "Act No. 13 of 2015",
            courseCategory = "criminal",
            portalName = "PLAC Legislation Archive",
            summary = "Modernizes federal criminal procedure including arrest, bail, plea bargains, remand timelines, and speedy trial management.",
            portalUrl = "https://placng.org/i/wp-content/uploads/2016/08/Administration-of-Criminal-Justice-Act-2015.pdf"
        ),
        EssentialLawItem(
            id = "evidence_act_2011",
            title = "Evidence Act 2011",
            citation = "Act No. 18 of 2011",
            courseCategory = "civil",
            portalName = "Refworld / WIPO Legal Portal",
            summary = "Governs admissibility, relevancy, electronically generated evidence (s. 84), confessional statements, burden of proof, and witnesses.",
            portalUrl = "https://www.refworld.org/cases,refworld,4de6940c2.html"
        ),
        EssentialLawItem(
            id = "land_use_act",
            title = "Land Use Act 1978",
            citation = "Cap. L5 LFN 2004",
            courseCategory = "property",
            portalName = "PLAC Laws of Nigeria",
            summary = "Vests land in each State Governor, governs statutory & customary Rights of Occupancy, Governor's consent (s. 22), and revocation.",
            portalUrl = "https://placng.org/lawsofnigeria/laws/L5.pdf"
        ),
        EssentialLawItem(
            id = "rpc_2023",
            title = "Rules of Professional Conduct for Legal Practitioners 2023",
            citation = "S.I. No. 19 of 2023",
            courseCategory = "ethics",
            portalName = "Statutory Instrument Portal",
            summary = "Regulates duties to clients, courts, and colleagues, mandatory stamp & seal (Rule 10), advertising restrictions, and AML compliance.",
            portalUrl = "https://thenigerialawyer.com/rules-of-professional-conduct-for-legal-practitioners-2023/"
        ),
        EssentialLawItem(
            id = "lpa_2004",
            title = "Legal Practitioners Act",
            citation = "Cap. L11 LFN 2004",
            courseCategory = "ethics",
            portalName = "PLAC Laws of Nigeria Compendium",
            summary = "Establishes the Body of Benchers, entitlement to practice, LPDC disciplinary framework, and recovery of legal practitioners' charges.",
            portalUrl = "https://placng.org/lawsofnigeria/"
        ),
        EssentialLawItem(
            id = "scpa_2004",
            title = "Sheriffs and Civil Process Act",
            citation = "Cap. S6 LFN 2004",
            courseCategory = "civil",
            portalName = "Nigerian Law Guru Legislation Portal",
            summary = "Governs inter-state service of court processes (ss. 96–99), writs of fi. fa., garnishee proceedings, and judgment enforcement.",
            portalUrl = "https://www.nigerianlawguru.com/legislations/S/Sheriffs%20and%20Civil%20Process%20Act.pdf"
        ),
        EssentialLawItem(
            id = "criminal_code",
            title = "Criminal Code Act",
            citation = "Cap. C38 LFN 2004",
            courseCategory = "criminal",
            portalName = "UNODC SHERLOC Legislation Portal",
            summary = "Defines substantive criminal offences, criminal responsibility, defences, and penalties applicable across Southern Nigerian jurisdictions.",
            portalUrl = "https://sherloc.unodc.org/cld/node/cld/legislation/nga/criminal_code_act.html"
        ),
        EssentialLawItem(
            id = "ama_2023",
            title = "Arbitration and Mediation Act 2023",
            citation = "Act of 2023",
            courseCategory = "corporate",
            portalName = "Lawyard Statutory Resource",
            summary = "Modern commercial ADR framework covering arbitration agreements, emergency arbitrators, third-party funding, and enforceable mediation settlements.",
            portalUrl = "https://lawyard.ng/arbitration-and-mediation-act-2023/"
        )
    )

    fun isSafeHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val parsed = try {
            java.net.URI(trimmed)
        } catch (_: Exception) {
            return false
        }
        return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }

    fun openOfficialPortal(context: Context, url: String): Result<Unit> {
        if (!isSafeHttpsUrl(url)) {
            return Result.failure(IllegalArgumentException("Only verified HTTPS legal portals can be opened."))
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: Exception) {
            Result.failure(IllegalStateException("No browser app found to open this external legal portal."))
        }
    }
}
