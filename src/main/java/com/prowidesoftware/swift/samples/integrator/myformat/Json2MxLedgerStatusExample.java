/*
 * Copyright (c) 2026 Prowide Inc.
 * All rights reserved. This program and the accompanying materials are made available under the terms of private
 * license agreements between Prowide Inc. and its commercial customers and partners.
 */
package com.prowidesoftware.swift.samples.integrator.myformat;

import com.prowidesoftware.swift.model.MxId;
import com.prowidesoftware.swift.myformat.FileFormat;
import com.prowidesoftware.swift.myformat.MappingRuleFailureException;
import com.prowidesoftware.swift.myformat.MappingTable;
import com.prowidesoftware.swift.myformat.MappingTableCSVLoader;
import com.prowidesoftware.swift.myformat.MyFormatEngine;
import com.prowidesoftware.swift.myformat.json.JsonReader;
import com.prowidesoftware.swift.myformat.mx.MxReader;
import com.prowidesoftware.swift.myformat.mx.MxWriter;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

/**
 * This example maps the event a distributed ledger platform reports for a transfer into a payment status report
 * (pacs.002) for the original pacs.008. It is the way back of {@link Mx2JsonLedgerTransferExample}.
 * <p>
 * The pacs.002 needs data from two sources: the references and agents of the original pacs.008, which the
 * application kept, and the status in the JSON event. Two mapping tables run one after the other on the same
 * writer, each with its own source.
 * <p>
 * The event structure and its status and reason values are illustrative, and have to be adapted to the platform in
 * use. The status mapping is a business decision: {@code ACSC} (settlement completed) is only right for a
 * {@code SETTLED} event when the transfer on the ledger is the final settlement. When the settlement is completed
 * outside the ledger, map it to {@code ACSP} (settlement in process) instead.
 * <p>
 * A missing or unknown status aborts the translation, instead of creating a pacs.002 without status. An unknown reason
 * is reported with the {@code NARR} (narrative) code; the reason code and text of the platform are always kept as
 * additional information.
 * <p>
 * The event identifier becomes the message identification, which is limited to 35 characters. The hyphens are removed
 * so that a UUID fits, and a longer identifier aborts the translation.
 *
 * @since 10.3.21
 */
public class Json2MxLedgerStatusExample {

    public static final String originalMapping = "Source,Transformation,Target,Mode\n"
            + "/Document/FIToFICstmrCdtTrf/GrpHdr/MsgId,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlGrpInf/OrgnlMsgId,\n"
            + "\"LITERAL(\"\"pacs.008.001.08\"\")\",,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlGrpInf/OrgnlMsgNmId,\n"
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/PmtId/InstrId,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlInstrId,\n"
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/PmtId/EndToEndId,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlEndToEndId,\n"
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/PmtId/TxId,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlTxId,\n"
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/PmtId/UETR,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/OrgnlUETR,\n"
            // the status travels in the opposite direction, so the agents are swapped
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/InstdAgt/FinInstnId/BICFI,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/InstgAgt/FinInstnId/BICFI,\n"
            + "/Document/FIToFICstmrCdtTrf/CdtTrfTxInf/InstgAgt/FinInstnId/BICFI,,"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/InstdAgt/FinInstnId/BICFI,\n";

    public static final String eventMapping = "Source,Transformation,Target,Mode\n"
            + "event.id,\"remove(\"\"-\"\");failIfNotMatches(\"\"^.{1,35}$\"\",\"\"event id does not fit in MsgId\"\")\","
            + "/Document/FIToFIPmtStsRpt/GrpHdr/MsgId,\n"
            + "event.timestamp,,/Document/FIToFIPmtStsRpt/GrpHdr/CreDtTm,\n"
            // an assertion ignores a missing element, CONCAT reads it as an empty text so that it is refused too
            + "CONCAT(event.status),\"failIfNotMatches(\"\"^(ACCEPTED|SETTLED|REJECTED)$\"\",\"\"unknown ledger status\"\")"
            + ";map(\"\"ACCEPTED\"\",\"\"ACSP\"\",\"\"SETTLED\"\",\"\"ACSC\"\",\"\"REJECTED\"\",\"\"RJCT\"\")\","
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/TxSts,\n"
            + "event.reason.code,\"map(\"\"INSUFFICIENT_BALANCE\"\",\"\"AM04\"\",\"\"UNKNOWN_ADDRESS\"\",\"\"AC01\"\")"
            + ";ifNotMatchesReplace(\"\"^(AM04|AC01)$\"\",\"\"NARR\"\")\","
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/StsRsnInf/Rsn/Cd,\n"
            + "\"CONCAT(event.reason.code, \"\" \"\", event.reason.text)\",stripToNull();left(105),"
            + "/Document/FIToFIPmtStsRpt/TxInfAndSts/StsRsnInf/AddtlInf,\n";

    public static void main(String[] args) {
        MappingTable originalTable = load(originalMapping, FileFormat.MX);
        MappingTable eventTable = load(eventMapping, FileFormat.JSON);

        // the application finds the original payment by the UETR of the event
        String original = Mx2JsonLedgerTransferExample.sample;

        System.out.println(status(original, event("ACCEPTED", null, null), originalTable, eventTable));
        System.out.println(status(original, event("SETTLED", null, null), originalTable, eventTable));
        System.out.println(status(
                original,
                event("REJECTED", "INSUFFICIENT_BALANCE", "Balance of the sender is too low"),
                originalTable,
                eventTable));
        System.out.println(status(
                original, event("REJECTED", "CONTRACT_PAUSED", "Transfers are paused"), originalTable, eventTable));

        // a status the mapping does not know is refused
        try {
            status(original, event("REORGANISED", null, null), originalTable, eventTable);
        } catch (MappingRuleFailureException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static String status(
            String pacs008, String event, MappingTable originalTable, MappingTable eventTable) {
        MxWriter writer = new MxWriter(new MxId("pacs.002.001.10"));
        MyFormatEngine.translate(new MxReader(pacs008), writer, originalTable.getRules());
        MyFormatEngine.translate(new JsonReader(event), writer, eventTable.getRules());
        return writer.message();
    }

    private static MappingTable load(String mapping, FileFormat sourceFormat) {
        MappingTableCSVLoader loader =
                new MappingTableCSVLoader(new ByteArrayInputStream(mapping.getBytes(StandardCharsets.UTF_8)));
        MappingTable table = loader.load("ledgerStatus", sourceFormat, FileFormat.MX);
        if (!loader.getProblems().isEmpty()) {
            throw new IllegalStateException("Problems loading the table: " + loader.getProblems());
        }
        if (!table.validate().isEmpty()) {
            throw new IllegalStateException("Problems in the mapping rules: " + table.validate());
        }
        return table;
    }

    private static String event(String status, String reasonCode, String reasonText) {
        String reason = reasonCode == null
                ? ""
                : ",\n    \"reason\": {\"code\": \"" + reasonCode + "\", \"text\": \"" + reasonText + "\"}";
        return "{\n"
                + "  \"event\": {\n"
                + "    \"id\": \"3f2504e0-4f89-41d3-9a0c-0305e82c3301\",\n"
                + "    \"timestamp\": \"2026-12-28T10:00:05+00:00\",\n"
                + "    \"uetr\": \"8a562c67-ca16-48ba-b074-65581be6f001\",\n"
                + "    \"status\": \"" + status + "\"" + reason + "\n"
                + "  }\n"
                + "}";
    }
}
