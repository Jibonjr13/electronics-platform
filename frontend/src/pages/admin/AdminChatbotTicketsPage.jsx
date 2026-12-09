import CustomSelect from '../../components/ui/CustomSelect';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  getSupportTickets,
  updateSupportTicket,
} from '../../api/homepageApi';

function AdminChatbotTicketsPage() {
  const client = useQueryClient();

  const query = useQuery({
    queryKey: ['admin-chatbot-tickets'],
    queryFn: getSupportTickets,
  });

  const mutation = useMutation({
    mutationFn: ({ id, status }) => updateSupportTicket(id, status),
    onSuccess: () => {
      client.invalidateQueries({
        queryKey: ['admin-chatbot-tickets'],
      });
    },
  });

  const tickets = query.data ?? [];

  return (
    <div className="space-y-5 p-4 sm:p-6 lg:p-8">
      <div>
        <p className="text-xs font-bold uppercase tracking-[0.15em] text-[#E87525]">
          Customer care
        </p>

        <h1 className="mt-1 text-2xl font-extrabold text-[#182238]">
          Chatbot Support Tickets
        </h1>

        <p className="mt-2 text-sm text-[#778195]">
          Requests submitted through the AI shopping assistant.
        </p>
      </div>

      {query.isLoading ? (
        <p className="text-sm text-[#778195]">
          Loading tickets…
        </p>
      ) : query.isError ? (
        <p className="rounded-lg bg-red-50 p-4 text-sm text-red-700">
          Could not load support tickets.
        </p>
      ) : tickets.length === 0 ? (
        <p className="rounded-xl border border-[#E1E5EC] bg-white p-6 text-sm text-[#778195]">
          No support tickets yet.
        </p>
      ) : (
        <div className="space-y-3">
          {tickets.map((ticket) => (
            <article
              key={ticket.id}
              className="rounded-xl border border-[#E1E5EC] bg-white p-4"
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-sm font-bold text-[#182238]">
                    #{ticket.id} · {ticket.subject}
                  </p>

                  <p className="mt-1 text-xs text-[#778195]">
                    {ticket.customerName} · {ticket.customerEmail} ·{' '}
                    {new Date(ticket.createdAt).toLocaleString()}
                  </p>
                </div>

                <CustomSelect size="sm" id="adminchatbotticketspage-status-1" name="adminchatbotticketspage_status_1"
                  aria-label={`Ticket ${ticket.id} status`}
                  value={ticket.status ?? ''}
                  disabled={mutation.isPending}
                  onChange={(e) =>
                    mutation.mutate({
                      id: ticket.id,
                      status: e.target.value,
                    })
                  }
                  className="rounded-lg border border-[#DDE2EA] px-3 py-2 text-xs font-semibold"
                >
                  <option>OPEN</option>
                  <option>IN_PROGRESS</option>
                  <option>RESOLVED</option>
                  <option>CLOSED</option>
                </CustomSelect>
              </div>

              <p className="mt-3 whitespace-pre-wrap text-sm leading-6 text-[#596579]">
                {ticket.message}
              </p>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}

export default AdminChatbotTicketsPage;