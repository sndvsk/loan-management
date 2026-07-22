package loan.web;

import loan.schedule.RepaymentSchedule;
import loan.schedule.ScheduleEntry;

/** No extra dependency — just build the CSV. */
final class CsvExporter {

    static String toCsv(RepaymentSchedule s) {
        StringBuilder sb = new StringBuilder("period,dueDate,payment,principal,interest,remainingBalance\n");
        for (ScheduleEntry e : s.entries()) {
            sb.append(e.period()).append(',')
              .append(e.dueDate()).append(',')
              .append(e.payment()).append(',')
              .append(e.principal()).append(',')
              .append(e.interest()).append(',')
              .append(e.remainingBalance()).append('\n');
        }
        return sb.toString();
    }

    private CsvExporter() {}
}
