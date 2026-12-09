import axiosClient from './axiosClient';

export const getHomepageContent = async () =>
    (await axiosClient.get('/homepage')).data;

export const getAdminBanners = async () =>
    (await axiosClient.get('/admin/homepage/banners')).data;

export const saveBanner = async (banner) =>
    (
        await axiosClient[banner.id ? 'put' : 'post'](
            banner.id
                ? `/admin/homepage/banners/${banner.id}`
                : '/admin/homepage/banners',
            banner
        )
    ).data;

export const deleteBanner = async (id) =>
    axiosClient.delete(`/admin/homepage/banners/${id}`);

export const getAdminAnnouncements = async () =>
    (await axiosClient.get('/admin/homepage/announcements')).data;

export const deleteAnnouncement = async (id) =>
    axiosClient.delete(`/admin/homepage/announcements/${id}`);

export const saveAnnouncement = async (announcement) =>
    (
        await axiosClient[announcement.id ? 'put' : 'post'](
            announcement.id
                ? `/admin/homepage/announcements/${announcement.id}`
                : '/admin/homepage/announcements',
            announcement
        )
    ).data;

export const saveAppSettings = async (settings) =>
    (
        await axiosClient.put(
            '/admin/homepage/app-download',
            settings
        )
    ).data;

export const getAdminFlashSales = async () =>
    (await axiosClient.get('/admin/homepage/flash-sales')).data;

export const saveFlashSale = async (sale) =>
    (
        await axiosClient[sale.id ? 'put' : 'post'](
            sale.id
                ? `/admin/homepage/flash-sales/${sale.id}`
                : '/admin/homepage/flash-sales',
            sale
        )
    ).data;

export const deleteFlashSale = async (id) =>
    axiosClient.delete(`/admin/homepage/flash-sales/${id}`);

export const uploadHomepageAsset = async (file) => {
    const body = new FormData();
    body.append('file', file);

    return (
        await axiosClient.post(
            '/admin/homepage/assets',
            body,
            {
                headers: {
                    'Content-Type': 'multipart/form-data',
                },
            }
        )
    ).data;
};

export const getSupportTickets = async () =>
    (await axiosClient.get('/admin/chatbot/support-tickets')).data;

export const updateSupportTicket = async (id, status) =>
    (
        await axiosClient.patch(
            `/admin/chatbot/support-tickets/${id}/status`,
            { status }
        )
    ).data;